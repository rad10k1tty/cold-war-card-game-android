package com.arpk.cwacg.engine

import com.arpk.cwacg.core.model.AgentRole
import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.EventKind
import com.arpk.cwacg.core.model.ObjectiveCard
import com.arpk.cwacg.core.model.Side

/**
 * Pure, deterministic rules engine (no Android dependencies).
 *
 *  - [newGame] creates a seeded match;
 *  - [legalActions] enumerates commands available to an actor;
 *  - [reduce] validates and applies a command, then advances automatic steps until a decision is needed;
 *  - [project] (see Projection.kt) builds a hidden-information-safe [PlayerView].
 *
 * Rule references (RM-xx) point to docs/RULES_MATRIX.md.
 */
class GameEngine(val catalog: Catalog, private val logging: Boolean = true) {

    private fun GameState.log(
        type: LogType,
        side: Side? = null,
        cards: List<String> = emptyList(),
        values: List<Int> = emptyList(),
        visibleTo: Side? = null,
    ): GameState = if (logging) appendLog(type, side, cards, values, visibleTo) else this


    // ------------------------------------------------------------------ setup

    fun newGame(matchId: String, seed: Long, firstBalanceHolder: Side? = null): GameState {
        val rng = Rng(seed)
        val objectives = rng.shuffled(catalog.objectives.map { it.id }) // RM-01
        val groups = rng.shuffled(catalog.groups.map { it.id }) // RM-02
        val balance = firstBalanceHolder ?: if (rng.nextInt(2) == 0) Side.CIA else Side.KGB // RM-11
        val sides = Side.entries.associateWith { side ->
            SideState(agents = catalog.agentsOf(side).associate { it.id to AgentStatus.AVAILABLE })
        }
        val s = GameState(
            matchId = matchId,
            seed = seed,
            rng = rng.state,
            balanceHolder = balance,
            objectiveDeck = objectives,
            groupDeck = groups,
            sides = sides,
            log = listOf(LogEntry(0, LogType.MATCH_STARTED)),
        )
        return advance(startRound(s))
    }

    // ------------------------------------------------------------------ queries

    fun objective(state: GameState): ObjectiveCard? = state.objectiveId?.let { catalog.objective(it) }

    fun influence(state: GameState, side: Side): Int =
        state.side(side).board.sumOf { catalog.group(it.id).influence } // RM-21 ready + mobilized both count

    fun score(state: GameState, side: Side): Int =
        state.side(side).captured.sumOf { catalog.objective(it).vp } // RM-60 score derived from captured cards

    fun scores(state: GameState): Map<Side, Int> = Side.entries.associateWith { score(state, it) }

    private fun ownsEvent(state: GameState, side: Side, kind: EventKind) = kind.cardId in state.side(side).captured

    private fun population(state: GameState) = objective(state)?.population ?: 0
    private fun stability(state: GameState) = objective(state)?.stability ?: 0

    private fun canRecruitInto(state: GameState, side: Side) =
        state.side(side).board.size < population(state) // RM-20

    fun ownerOfGroup(state: GameState, groupId: String): Side? =
        Side.entries.firstOrNull { s -> state.side(s).board.any { it.id == groupId } }

    /** Legal power targets for activating [groupId] owned by [actor]. Empty = activation illegal. */
    fun activationTargets(state: GameState, actor: Side, groupId: String): List<String> {
        val group = catalog.group(groupId)
        val others = Side.entries.flatMap { s -> state.side(s).board.map { it.id } }.filter { it != groupId }
        val opp = actor.opponent
        return when (group.category) {
            Category.MILITARY -> others // RM-30
            Category.POLITICAL -> others.filter { t -> // RM-31
                val holder = ownerOfGroup(state, t)
                if (holder == actor) {
                    state.side(opp).board.size < population(state) &&
                        influence(state, opp) + catalog.group(t).influence <= stability(state)
                } else {
                    state.side(actor).board.size < population(state)
                }
            }
            Category.ECONOMIC -> others.filter { catalog.group(it).category != Category.ECONOMIC } // RM-32
            Category.MEDIA -> if (state.groupDeck.isNotEmpty()) listOf(MEDIA_TARGET) else emptyList() // RM-33
        }
    }

    fun legalActions(state: GameState, actor: Side): List<GameAction> {
        val p = state.current ?: return emptyList()
        if (p.owner != null && p.owner != actor) return emptyList()
        return when (p) {
            is PendingDecision.ChooseFirstPlayer -> Side.entries.map { GameAction.ChooseFirst(actor, it) }
            is PendingDecision.AnalystReorder -> permutations(p.cards).map { GameAction.ReorderGroups(actor, it) }
            is PendingDecision.ChooseAgent -> state.side(actor).agents
                .filterValues { it == AgentStatus.AVAILABLE }.keys.sorted()
                .map { GameAction.AssignAgent(actor, it) }
            is PendingDecision.InfluenceTurn -> influenceActions(state, actor)
            is PendingDecision.MediaInspect -> buildList {
                if (canRecruitInto(state, actor)) add(GameAction.MediaDecision(actor, MediaChoice.RECRUIT))
                add(GameAction.MediaDecision(actor, MediaChoice.DISCARD))
                add(GameAction.MediaDecision(actor, MediaChoice.KEEP))
            }
            is PendingDecision.NobelOption -> listOf(GameAction.NobelDecision(actor, true), GameAction.NobelDecision(actor, false))
            is PendingDecision.DoubleAgentLeave -> p.choices.map { GameAction.DoubleAgentLeave(actor, it) }
            is PendingDecision.RoundReview -> listOf(GameAction.Continue(actor))
            is PendingDecision.OlympicOption -> p.choices.map { GameAction.OlympicDecision(actor, it) } +
                GameAction.OlympicDecision(actor, null)
            is PendingDecision.SpaceRaceOption -> permutations(p.cards).map { GameAction.SpaceRaceDecision(actor, it) } +
                GameAction.SpaceRaceDecision(actor, null)
        }
    }

    private fun influenceActions(state: GameState, actor: Side): List<GameAction> {
        val me = state.side(actor)
        val opp = state.side(actor.opponent)
        val canRecruit = state.groupDeck.isNotEmpty() && canRecruitInto(state, actor)
        val result = mutableListOf<GameAction>()
        if (canRecruit) result += GameAction.Recruit(actor)
        val mustRecruit = me.board.isEmpty() // RM-22
        if (!mustRecruit) {
            for (g in me.board.filter { !it.mobilized }) { // RM-23 only ready groups can be mobilized
                for (t in activationTargets(state, actor, g.id)) {
                    result += GameAction.Activate(actor, g.id, if (t == MEDIA_TARGET) null else t)
                }
            }
        }
        // RM-22: a player with no groups must recruit; if recruiting is impossible (empty deck) he may pass (engine fallback, RM-90).
        if (!mustRecruit || !canRecruit) result += GameAction.Pass(actor)
        // Events (RM-70..75)
        if (ownsEvent(state, actor, EventKind.LIVE_BENEFIT) && state.groupDiscard.isNotEmpty() && canRecruitInto(state, actor)) {
            result += GameAction.UseLiveBenefit(actor)
        }
        if (!mustRecruit && ownsEvent(state, actor, EventKind.NUCLEAR_ESCALATION)) {
            val military = militaryInPlay(state)
            if (military.isNotEmpty()) result += GameAction.UseNuclearEscalation(actor, military)
        }
        if (ownsEvent(state, actor, EventKind.SUMMIT_MEETING) && opp.agentX != null && !me.summitIntel && !opp.agentXRevealed) {
            result += GameAction.UseSummitMeeting(actor)
        }
        return result
    }

    private fun militaryInPlay(state: GameState): List<String> =
        Side.entries.flatMap { s -> state.side(s).board.map { it.id } }
            .filter { catalog.group(it).category == Category.MILITARY }
            .sortedBy { catalog.group(it).influence }

    // ------------------------------------------------------------------ reduce

    fun reduce(state: GameState, action: GameAction): Transition {
        if (state.step == Step.GAME_OVER) return Transition.Rejected("Game is over")
        val p = state.current ?: return Transition.Rejected("No pending decision")
        if (p.owner != null && p.owner != action.actor) return Transition.Rejected("Not ${action.actor}'s decision")
        val error = validate(state, p, action)
        if (error != null) return Transition.Rejected(error)
        val applied = apply(state, p, action)
        return Transition.Accepted(advance(applied.copy(actionCount = applied.actionCount + 1)))
    }

    private fun validate(state: GameState, p: PendingDecision, a: GameAction): String? = when (a) {
        is GameAction.ReorderGroups -> if (p is PendingDecision.AnalystReorder && isPermutation(a.order, p.cards)) null else "Illegal reorder"
        is GameAction.SpaceRaceDecision -> if (p is PendingDecision.SpaceRaceOption && (a.order == null || isPermutation(a.order, p.cards))) null else "Illegal Space Race order"
        is GameAction.UseNuclearEscalation -> {
            val legal = p is PendingDecision.InfluenceTurn && legalActions(state, a.actor).any { it is GameAction.UseNuclearEscalation }
            if (legal && isPermutation(a.discardOrder, militaryInPlay(state))) null else "Illegal Nuclear Escalation"
        }
        else -> if (a in legalActions(state, a.actor)) null else "Illegal action $a"
    }

    private fun apply(s: GameState, p: PendingDecision, a: GameAction): GameState {
        val rest = s.pending.drop(1)
        val base = s.copy(pending = rest)
        return when (a) {
            is GameAction.ChooseFirst -> base.copy(firstPlayer = a.first)
                .log(LogType.FIRST_PLAYER_CHOSEN, side = a.first, values = listOf(if (a.actor == a.first) 1 else 0))
            is GameAction.ReorderGroups -> base.copy(groupDeck = a.order + base.groupDeck.drop(a.order.size))
                .updateSide(a.actor) { it.copy(analystPending = false) }
                .log(LogType.ANALYST_REORDERED, side = a.actor)
                .log(LogType.ANALYST_REORDERED, side = a.actor, cards = a.order, visibleTo = a.actor)
            is GameAction.AssignAgent -> assignAgent(base, a)
            is GameAction.Recruit -> {
                val top = base.groupDeck.first()
                base.copy(groupDeck = base.groupDeck.drop(1))
                    .updateSide(a.actor) { it.copy(board = it.board + BoardGroup(top)) }
                    .log(LogType.RECRUITED, side = a.actor, cards = listOf(top))
                    .endInfluenceAction(a.actor)
            }
            is GameAction.Activate -> activate(base, a)
            is GameAction.MediaDecision -> mediaDecision(base, p as PendingDecision.MediaInspect, a)
            is GameAction.Pass -> {
                val passes = base.consecutivePasses + 1
                val logged = base.copy(consecutivePasses = passes).log(LogType.PASSED, side = a.actor, values = listOf(passes))
                if (passes >= 2) beginCeaseFire(logged) // RM-25
                else logged.copy(activePlayer = a.actor.opponent, pending = listOf(PendingDecision.InfluenceTurn(a.actor.opponent)))
            }
            is GameAction.UseLiveBenefit -> {
                val top = base.groupDiscard.last()
                consumeEvent(base, a.actor, EventKind.LIVE_BENEFIT)
                    .copy(groupDiscard = base.groupDiscard.dropLast(1))
                    .updateSide(a.actor) { it.copy(board = it.board + BoardGroup(top)) }
                    .log(LogType.LIVE_BENEFIT_RECRUITED, side = a.actor, cards = listOf(top))
                    .endInfluenceAction(a.actor)
            }
            is GameAction.UseNuclearEscalation -> {
                var t = consumeEvent(base, a.actor, EventKind.NUCLEAR_ESCALATION)
                for (id in a.discardOrder) t = removeFromBoards(t, id).copy(groupDiscard = t.groupDiscard + id)
                t.log(LogType.NUCLEAR_DISCARDED, side = a.actor, cards = a.discardOrder).endInfluenceAction(a.actor)
            }
            is GameAction.UseSummitMeeting -> {
                val oppAgent = base.side(a.actor.opponent).agentX!!
                consumeEvent(base, a.actor, EventKind.SUMMIT_MEETING)
                    .updateSide(a.actor) { it.copy(summitIntel = true) }
                    .log(LogType.SUMMIT_REVEALED, side = a.actor, cards = listOf(oppAgent), visibleTo = a.actor)
                    // RM-75: Summit Meeting does not replace the turn's action (interpretation, see matrix).
                    .copy(pending = listOf(PendingDecision.InfluenceTurn(a.actor)))
            }
            is GameAction.NobelDecision -> {
                if (!a.use) base else {
                    val r = base.resolution!!
                    consumeEvent(base, a.actor, EventKind.NOBEL_PEACE_PRIZE)
                        .copy(resolution = r.copy(nobelUsed = r.nobelUsed + a.actor))
                }
            }
            is GameAction.DoubleAgentLeave -> base
                .updateSide(a.actor.opponent) { it.copy(agents = it.agents + (a.agentId to AgentStatus.LEAVE)) }
                .log(LogType.DOUBLE_AGENT_LEAVE, side = a.actor, cards = listOf(a.agentId))
            is GameAction.Continue -> base
            is GameAction.OlympicDecision -> if (a.agentId == null) base else {
                consumeEvent(base, a.actor, EventKind.OLYMPIC_GAMES)
                    .updateSide(a.actor) { it.copy(agents = it.agents + (a.agentId to AgentStatus.LEAVE)) }
                    .log(LogType.OLYMPIC_RESTORED, side = a.actor, cards = listOf(a.agentId))
            }
            is GameAction.SpaceRaceDecision -> if (a.order == null) base else {
                consumeEvent(base, a.actor, EventKind.SPACE_RACE)
                    .copy(objectiveDeck = a.order + base.objectiveDeck.drop(a.order.size))
                    .log(LogType.SPACE_RACE_REORDERED, side = a.actor)
                    .log(LogType.SPACE_RACE_REORDERED, side = a.actor, cards = a.order, visibleTo = a.actor)
            }
        }
    }

    private fun assignAgent(s: GameState, a: GameAction.AssignAgent): GameState =
        s.updateSide(a.actor) { it.copy(agentX = a.agentId, agents = it.agents + (a.agentId to AgentStatus.ASSIGNED)) }
            .log(LogType.AGENT_ASSIGNED, side = a.actor)
            .log(LogType.AGENT_ASSIGNED_PRIVATE, side = a.actor, cards = listOf(a.agentId), visibleTo = a.actor)

    private fun activate(s: GameState, a: GameAction.Activate): GameState {
        val group = catalog.group(a.groupId)
        var t = s.updateSide(a.actor) { st ->
            st.copy(board = st.board.map { if (it.id == a.groupId) it.copy(mobilized = true) else it })
        }.log(LogType.ACTIVATED, side = a.actor, cards = listOfNotNull(a.groupId, a.targetId))
        when (group.category) {
            Category.MILITARY -> {
                val target = a.targetId!!
                val owner = ownerOfGroup(t, target)
                t = removeFromBoards(t, target).copy(groupDiscard = t.groupDiscard + target)
                    .log(LogType.GROUP_DESTROYED, side = owner, cards = listOf(target))
            }
            Category.POLITICAL -> {
                val target = a.targetId!!
                val from = ownerOfGroup(t, target)!!
                val g = t.side(from).board.first { it.id == target }
                t = removeFromBoards(t, target).updateSide(from.opponent) { it.copy(board = it.board + g) }
                    .log(LogType.GROUP_MOVED, side = from.opponent, cards = listOf(target))
            }
            Category.ECONOMIC -> {
                val target = a.targetId!!
                val owner = ownerOfGroup(t, target)!!
                var newState = false
                t = t.updateSide(owner) { st ->
                    st.copy(board = st.board.map { if (it.id == target) it.copy(mobilized = !it.mobilized).also { b -> newState = b.mobilized } else it })
                }.log(LogType.GROUP_TOGGLED, side = owner, cards = listOf(target), values = listOf(if (newState) 1 else 0))
            }
            Category.MEDIA -> {
                val top = t.groupDeck.first()
                return t.log(LogType.MEDIA_INSPECTED, side = a.actor)
                    .copy(pending = listOf(PendingDecision.MediaInspect(a.actor, top, a.groupId)))
            }
        }
        return t.endInfluenceAction(a.actor)
    }

    private fun mediaDecision(s: GameState, p: PendingDecision.MediaInspect, a: GameAction.MediaDecision): GameState {
        val t = when (a.choice) {
            MediaChoice.RECRUIT -> s.copy(groupDeck = s.groupDeck.drop(1))
                .updateSide(a.actor) { it.copy(board = it.board + BoardGroup(p.cardId)) }
                .log(LogType.MEDIA_RECRUITED, side = a.actor, cards = listOf(p.cardId))
            MediaChoice.DISCARD -> s.copy(groupDeck = s.groupDeck.drop(1), groupDiscard = s.groupDiscard + p.cardId)
                .log(LogType.MEDIA_DISCARDED, side = a.actor, cards = listOf(p.cardId))
            MediaChoice.KEEP -> s.log(LogType.MEDIA_KEPT, side = a.actor)
                .log(LogType.MEDIA_KEPT, side = a.actor, cards = listOf(p.cardId), visibleTo = a.actor)
        }
        return t.endInfluenceAction(a.actor)
    }

    private fun GameState.endInfluenceAction(actor: Side): GameState =
        copy(consecutivePasses = 0, activePlayer = actor.opponent, pending = listOf(PendingDecision.InfluenceTurn(actor.opponent))) // RM-25

    private fun removeFromBoards(s: GameState, groupId: String): GameState {
        val owner = ownerOfGroup(s, groupId) ?: return s
        return s.updateSide(owner) { st -> st.copy(board = st.board.filter { it.id != groupId }) }
    }

    private fun consumeEvent(s: GameState, side: Side, kind: EventKind): GameState = // RM-70
        s.updateSide(side) { it.copy(captured = it.captured - kind.cardId) }
            .copy(objectiveDiscard = s.objectiveDiscard + kind.cardId)
            .log(LogType.EVENT_USED, side = side, cards = listOf(kind.cardId), values = listOf(catalog.objective(kind.cardId).vp))

    // ------------------------------------------------------------------ automatic flow

    /** Runs automatic steps until a decision is pending or the match is over. */
    private fun advance(state: GameState): GameState {
        var s = state
        var guard = 0
        while (s.pending.isEmpty() && s.step != Step.GAME_OVER) {
            check(guard++ < 64) { "Engine failed to reach a decision point" }
            s = when (s.step) {
                Step.BRIEFING_DECISIONS -> beginPlanning(s)
                Step.PLANNING_CHOICES -> endPlanning(s)
                Step.INFLUENCE_TURNS -> beginCeaseFire(s)
                Step.CEASE_FIRE_DECISIONS -> beginDebrief(resolveCeaseFire(s))
                Step.DEBRIEF_RESOLVE -> resolveNextAgent(s)
                Step.ROUND_REVIEW -> beginDetente(s)
                Step.DETENTE_EVENTS -> endDetente(s)
                Step.GAME_OVER -> s
            }
        }
        return s
    }

    private fun startRound(state: GameState): GameState {
        var s = state.copy(round = state.round + 1, step = Step.BRIEFING_DECISIONS, resolution = null, firstPlayer = null, activePlayer = null)
        if (s.objectiveDeck.isEmpty()) return endGame(state, OutcomeReason.OBJECTIVES_EXHAUSTED) // RM-91
        val objective = s.objectiveDeck.first()
        s = s.copy(objectiveId = objective, objectiveDeck = s.objectiveDeck.drop(1))
            .log(LogType.ROUND_STARTED, values = listOf(s.round))
            .log(LogType.OBJECTIVE_REVEALED, cards = listOf(objective))
        // RM-11 balance token
        if (s.round > 1) {
            val sc = scores(s)
            val holder = when {
                sc.getValue(Side.CIA) < sc.getValue(Side.KGB) -> Side.CIA
                sc.getValue(Side.KGB) < sc.getValue(Side.CIA) -> Side.KGB
                s.lastBothDisorder -> s.balanceHolder
                s.lastCeaseFireWinner != null -> s.lastCeaseFireWinner!!.opponent
                else -> s.balanceHolder
            }
            s = s.copy(balanceHolder = holder)
            // RM-12 return discard to deck and shuffle (skipped on turn one)
            val rng = Rng(s.rng)
            val deck = rng.shuffled(s.groupDeck + s.groupDiscard)
            s = s.copy(groupDeck = deck, groupDiscard = emptyList(), rng = rng.state).log(LogType.GROUPS_SHUFFLED)
        }
        s = s.log(LogType.BALANCE_ASSIGNED, side = s.balanceHolder)
        val queue = mutableListOf<PendingDecision>()
        // RM-13 pending Analyst reorder(s), balance holder's first for determinism
        for (side in listOf(s.balanceHolder, s.balanceHolder.opponent)) {
            if (s.side(side).analystPending) {
                if (s.groupDeck.isNotEmpty()) queue += PendingDecision.AnalystReorder(side, s.groupDeck.take(3))
                else s = s.updateSide(side) { it.copy(analystPending = false) }
            }
        }
        queue += PendingDecision.ChooseFirstPlayer(s.balanceHolder) // RM-14
        return s.copy(pending = queue)
    }

    private fun beginPlanning(state: GameState): GameState {
        var s = state.copy(step = Step.PLANNING_CHOICES)
        val first = s.firstPlayer ?: s.balanceHolder
        // RM-41: a side holding Double Agent intel chooses after the opponent.
        val order = when {
            s.side(Side.CIA).doubleAgentIntel && !s.side(Side.KGB).doubleAgentIntel -> listOf(Side.KGB, Side.CIA)
            s.side(Side.KGB).doubleAgentIntel && !s.side(Side.CIA).doubleAgentIntel -> listOf(Side.CIA, Side.KGB)
            else -> listOf(first, first.opponent)
        }
        val queue = mutableListOf<PendingDecision>()
        for (side in order) {
            if (s.side(side).agents.values.any { it == AgentStatus.AVAILABLE }) {
                queue += PendingDecision.ChooseAgent(side)
            } else {
                s = s.log(LogType.NO_AGENT_AVAILABLE, side = side) // RM-92 fallback
            }
        }
        return s.copy(pending = queue)
    }

    private fun endPlanning(state: GameState): GameState {
        var s = state
        for (side in Side.entries) {
            val st = s.side(side)
            if (st.doubleAgentIntel && s.side(side.opponent).agentX != null) {
                s = s.log(LogType.DOUBLE_AGENT_INTEL_SEEN, side = side, cards = listOf(s.side(side.opponent).agentX!!), visibleTo = side)
            }
            val returned = st.agents.filterValues { it == AgentStatus.LEAVE }.keys.sorted()
            s = s.updateSide(side) { ss ->
                ss.copy(agents = ss.agents.mapValues { (_, v) -> if (v == AgentStatus.LEAVE) AgentStatus.AVAILABLE else v }, doubleAgentIntel = false)
            }
            if (returned.isNotEmpty()) s = s.log(LogType.LEAVE_RETURNED, side = side, cards = returned) // RM-42
        }
        val first = s.firstPlayer ?: s.balanceHolder
        return s.copy(step = Step.INFLUENCE_TURNS, activePlayer = first, consecutivePasses = 0, pending = listOf(PendingDecision.InfluenceTurn(first)))
    }

    private fun beginCeaseFire(state: GameState): GameState {
        val obj = objective(state)!!
        val inf = Side.entries.associateWith { influence(state, it) }
        val disorder = Side.entries.filter { inf.getValue(it) > obj.stability } // RM-50
        var dominant: Side? = null
        var bias: Category? = null
        var unresolved = false
        when (disorder.size) {
            0 -> {
                val c = inf.getValue(Side.CIA); val k = inf.getValue(Side.KGB)
                if (c != k) dominant = if (c > k) Side.CIA else Side.KGB
                else {
                    val (winner, cat) = biasTieBreak(state, obj) // RM-51
                    dominant = winner; bias = cat; unresolved = winner == null
                }
            }
            1 -> dominant = disorder.first().opponent // RM-52
            else -> dominant = null // RM-53
        }
        var s = state.copy(
            step = Step.CEASE_FIRE_DECISIONS,
            activePlayer = null,
            pending = emptyList(),
            resolution = Resolution(influence = inf, stability = obj.stability, disorder = disorder, dominant = dominant, biasCategory = bias, tieUnresolved = unresolved),
        ).log(LogType.INFLUENCE_ENDED).log(LogType.CEASE_FIRE, values = listOf(inf.getValue(Side.CIA), inf.getValue(Side.KGB), obj.stability))
        if (bias != null) s = s.log(LogType.BIAS_DECIDED, side = dominant, values = listOf(bias.ordinal))
        if (unresolved) s = s.log(LogType.TIE_UNRESOLVED)
        if (dominant != null) s = s.log(LogType.TOKEN_PLACED, side = dominant)
        // RM-71 Nobel Peace Prize: option for a side in civil disorder whose Agent X would be terminated.
        val queue = disorder.filter { side ->
            val ax = s.side(side).agentX
            ax != null && catalog.agent(ax).role != AgentRole.DEPUTY_DIRECTOR && ownsEvent(s, side, EventKind.NOBEL_PEACE_PRIZE)
        }.map { PendingDecision.NobelOption(it) }
        return s.copy(pending = queue)
    }

    /** RM-51: compare the single strongest group of each bias category in order. */
    fun biasTieBreak(state: GameState, obj: ObjectiveCard): Pair<Side?, Category?> {
        for (cat in obj.bias) {
            val best = Side.entries.associateWith { side ->
                state.side(side).board.map { catalog.group(it.id) }.filter { it.category == cat }.maxOfOrNull { it.influence } ?: 0
            }
            val c = best.getValue(Side.CIA); val k = best.getValue(Side.KGB)
            if (c != k) return (if (c > k) Side.CIA else Side.KGB) to cat
        }
        return null to null
    }

    private fun resolveCeaseFire(state: GameState): GameState {
        var s = state
        var r = s.resolution!!
        for (side in r.disorder) {
            s = s.log(LogType.CIVIL_DISORDER, side = side)
            val ax = s.side(side).agentX ?: continue
            r = r.copy(revealed = r.revealed + (side to ax))
            s = s.log(LogType.AGENT_REVEALED, side = side, cards = listOf(ax))
            val newStatus = when {
                catalog.agent(ax).role == AgentRole.DEPUTY_DIRECTOR -> AgentStatus.AVAILABLE.also { s = s.log(LogType.AGENT_IMMUNE, side = side, cards = listOf(ax)) }
                side in r.nobelUsed -> AgentStatus.LEAVE.also { s = s.log(LogType.AGENT_SAVED_BY_NOBEL, side = side, cards = listOf(ax)) }
                else -> AgentStatus.TERMINATED.also {
                    s = s.log(LogType.AGENT_TERMINATED, side = side, cards = listOf(ax))
                    r = r.copy(terminated = r.terminated + ax)
                }
            }
            s = s.updateSide(side) { it.copy(agents = it.agents + (ax to newStatus), agentXRevealed = true, agentXHandledAtCeaseFire = true) }
        }
        val obj = s.objectiveId!!
        when (r.disorder.size) {
            1 -> { // RM-52 opponent claims immediately
                val claimant = r.disorder.first().opponent
                s = s.updateSide(claimant) { it.copy(captured = it.captured + obj) }.log(LogType.OBJECTIVE_CLAIMED, side = claimant, cards = listOf(obj))
                r = r.copy(claimedByDisorder = true, objectiveResolved = true, objectiveRecipient = claimant)
            }
            2 -> { // RM-53 objective to bottom, unclaimed
                s = s.copy(objectiveDeck = s.objectiveDeck + obj).log(LogType.OBJECTIVE_TO_BOTTOM, cards = listOf(obj))
                r = r.copy(objectiveResolved = true, objectiveToBottom = true)
            }
        }
        return s.copy(resolution = r, lastCeaseFireWinner = r.dominant, lastBothDisorder = r.disorder.size == 2)
    }

    private fun beginDebrief(state: GameState): GameState {
        var s = state
        var r = s.resolution!!
        val resolving = Side.entries.filter { side ->
            val st = s.side(side)
            st.agentX != null && !st.agentXHandledAtCeaseFire
        }
        for (side in resolving) { // RM-55 reveal surviving Agents X
            val ax = s.side(side).agentX!!
            r = r.copy(revealed = r.revealed + (side to ax))
            s = s.updateSide(side) { it.copy(agentXRevealed = true) }.log(LogType.AGENT_REVEALED, side = side, cards = listOf(ax))
        }
        val order = resolving.sortedWith(compareBy({ catalog.agent(s.side(it).agentX!!).initiative }, { it.ordinal })) // RM-56
        return s.copy(step = Step.DEBRIEF_RESOLVE, resolution = r.copy(debriefOrder = order, cursor = 0))
    }

    private fun resolveNextAgent(state: GameState): GameState {
        val r0 = state.resolution!!
        if (r0.cursor >= r0.debriefOrder.size) return finishDebrief(state)
        val side = r0.debriefOrder[r0.cursor]
        var r = r0.copy(cursor = r0.cursor + 1)
        var s = state.copy(resolution = r)
        val agentId = s.side(side).agentX!!
        if (s.side(side).agents[agentId] == AgentStatus.TERMINATED) return s // terminated earlier this debriefing (Assassin)
        val role = catalog.agent(agentId).role
        val oppAgent = s.side(side.opponent).agentX
        val oppResolves = side.opponent in r.debriefOrder && oppAgent != null &&
            s.side(side.opponent).agents[oppAgent] != AgentStatus.TERMINATED
        val mirrored = oppResolves && catalog.agent(oppAgent!!).role == role
        val dominant = r.dominant
        when (role) {
            AgentRole.MASTER_SPY -> { // RM-57
                if (!r.objectiveResolved && dominant != null) {
                    val recipient = dominant.opponent
                    s = s.updateSide(recipient) { it.copy(captured = it.captured + s.objectiveId!!) }
                        .log(LogType.MASTER_SPY_EFFECT, side = side)
                        .log(LogType.OBJECTIVE_CLAIMED, side = recipient, cards = listOf(s.objectiveId!!))
                    r = r.copy(objectiveResolved = true, objectiveRecipient = recipient)
                } else {
                    s = s.log(LogType.AGENT_NO_EFFECT, side = side, cards = listOf(agentId))
                }
            }
            AgentRole.DEPUTY_DIRECTOR -> s = s.log(LogType.AGENT_NO_EFFECT, side = side, cards = listOf(agentId)) // RM-58
            AgentRole.DOUBLE_AGENT -> { // RM-59
                if (mirrored && dominant != side) {
                    s = s.log(LogType.AGENT_SKIPPED_PAIR, side = side, cards = listOf(agentId))
                } else if (dominant == side) {
                    val choices = s.side(side.opponent).agents.filterValues { it == AgentStatus.AVAILABLE }.keys.sorted()
                    if (choices.isEmpty()) s = s.log(LogType.AGENT_NO_EFFECT, side = side, cards = listOf(agentId))
                    else s = s.copy(pending = listOf(PendingDecision.DoubleAgentLeave(side, choices)))
                } else {
                    s = s.updateSide(side) { it.copy(doubleAgentIntel = true) }.log(LogType.DOUBLE_AGENT_INTEL, side = side)
                }
            }
            AgentRole.ANALYST -> { // RM-61
                if (mirrored && dominant != null && dominant == side) {
                    s = s.log(LogType.AGENT_SKIPPED_PAIR, side = side, cards = listOf(agentId))
                } else {
                    s = s.updateSide(side) { it.copy(analystPending = true) }.log(LogType.ANALYST_EFFECT, side = side)
                }
            }
            AgentRole.ASSASSIN -> { // RM-62
                if (dominant == side && !r.claimedByDisorder) {
                    if (oppAgent != null && s.side(side.opponent).agents[oppAgent] == AgentStatus.ASSIGNED) {
                        if (catalog.agent(oppAgent).role == AgentRole.DEPUTY_DIRECTOR) {
                            s = s.log(LogType.AGENT_IMMUNE, side = side.opponent, cards = listOf(oppAgent))
                        } else {
                            s = s.updateSide(side.opponent) { it.copy(agents = it.agents + (oppAgent to AgentStatus.TERMINATED)) }
                                .log(LogType.ASSASSIN_EFFECT, side = side)
                                .log(LogType.AGENT_TERMINATED, side = side.opponent, cards = listOf(oppAgent))
                            r = r.copy(terminated = r.terminated + oppAgent)
                        }
                    }
                    if (!r.objectiveResolved) {
                        s = s.copy(objectiveDeck = s.objectiveDeck + s.objectiveId!!).log(LogType.OBJECTIVE_TO_BOTTOM, cards = listOf(s.objectiveId!!))
                        r = r.copy(objectiveResolved = true, objectiveToBottom = true)
                    }
                } else {
                    s = s.log(LogType.AGENT_NO_EFFECT, side = side, cards = listOf(agentId))
                }
            }
            AgentRole.DIRECTOR -> { // RM-63
                if (dominant == side && s.objectiveDeck.isNotEmpty()) {
                    val bottom = s.objectiveDeck.last()
                    s = s.copy(objectiveDeck = s.objectiveDeck.dropLast(1))
                        .updateSide(side) { it.copy(captured = it.captured + bottom) }
                        .log(LogType.DIRECTOR_EFFECT, side = side, cards = listOf(bottom))
                    r = r.copy(directorClaims = r.directorClaims + (side to bottom))
                } else {
                    s = s.log(LogType.AGENT_NO_EFFECT, side = side, cards = listOf(agentId))
                }
            }
        }
        return s.copy(resolution = r)
    }

    private fun finishDebrief(state: GameState): GameState {
        var s = state
        var r = s.resolution!!
        val obj = s.objectiveId!!
        if (!r.objectiveResolved) {
            val dom = r.dominant
            if (dom != null) { // RM-64
                s = s.updateSide(dom) { it.copy(captured = it.captured + obj) }.log(LogType.OBJECTIVE_CLAIMED, side = dom, cards = listOf(obj))
                r = r.copy(objectiveResolved = true, objectiveRecipient = dom)
            } else { // RM-93 fallback: unresolvable tie
                s = s.copy(objectiveDeck = s.objectiveDeck + obj).log(LogType.OBJECTIVE_TO_BOTTOM, cards = listOf(obj))
                r = r.copy(objectiveResolved = true, objectiveToBottom = true)
            }
        }
        val report = RoundReport(
            round = s.round, objectiveId = obj, influence = r.influence, stability = r.stability, disorder = r.disorder,
            dominant = r.dominant, biasCategory = r.biasCategory, tieUnresolved = r.tieUnresolved, revealed = r.revealed,
            objectiveRecipient = r.objectiveRecipient, objectiveToBottom = r.objectiveToBottom, directorClaims = r.directorClaims,
            terminated = r.terminated,
        )
        return s.copy(resolution = r, lastReport = report, step = Step.ROUND_REVIEW, pending = listOf(PendingDecision.RoundReview()))
    }

    private fun beginDetente(state: GameState): GameState {
        var s = state.copy(step = Step.DETENTE_EVENTS)
        for (side in Side.entries) { // RM-65
            val st = s.side(side)
            val ax = st.agentX
            if (ax != null && st.agents[ax] == AgentStatus.ASSIGNED) {
                val status = if (catalog.agent(ax).role == AgentRole.DEPUTY_DIRECTOR) AgentStatus.AVAILABLE else AgentStatus.LEAVE
                s = s.updateSide(side) { it.copy(agents = it.agents + (ax to status)) }
                    .log(LogType.AGENTS_TO_LEAVE, side = side, cards = listOf(ax), values = listOf(if (status == AgentStatus.LEAVE) 1 else 0))
            }
            s = s.updateSide(side) { it.copy(agentX = null, agentXRevealed = false, agentXHandledAtCeaseFire = false, summitIntel = false) }
        }
        val discarded = Side.entries.flatMap { s.side(it).board.map { b -> b.id } } // RM-66
        s = s.copy(groupDiscard = s.groupDiscard + discarded)
        for (side in Side.entries) s = s.updateSide(side) { it.copy(board = emptyList()) }
        s = s.log(LogType.GROUPS_DISCARDED, cards = discarded)
        val queue = mutableListOf<PendingDecision>()
        for (side in listOf(s.balanceHolder, s.balanceHolder.opponent)) { // RM-72, RM-74
            if (ownsEvent(s, side, EventKind.OLYMPIC_GAMES)) {
                val terminated = s.side(side).agents.filterValues { it == AgentStatus.TERMINATED }.keys.sorted()
                if (terminated.isNotEmpty()) queue += PendingDecision.OlympicOption(side, terminated)
            }
            if (ownsEvent(s, side, EventKind.SPACE_RACE) && s.objectiveDeck.isNotEmpty()) {
                queue += PendingDecision.SpaceRaceOption(side, s.objectiveDeck.take(3))
            }
        }
        return s.copy(pending = queue)
    }

    private fun endDetente(state: GameState): GameState {
        val sc = scores(state)
        var s = state.log(LogType.SCORES, values = listOf(sc.getValue(Side.CIA), sc.getValue(Side.KGB)))
        val c = sc.getValue(Side.CIA); val k = sc.getValue(Side.KGB)
        if (c >= VICTORY_POINTS || k >= VICTORY_POINTS) { // RM-80
            if (c != k) return endGame(s, OutcomeReason.VICTORY_POINTS)
            s = s.log(LogType.EXTENDED_MATCH, values = listOf(c)) // RM-81
        }
        return startRound(s)
    }

    private fun endGame(state: GameState, reason: OutcomeReason): GameState {
        val sc = scores(state)
        val c = sc.getValue(Side.CIA); val k = sc.getValue(Side.KGB)
        val winner = when { c > k -> Side.CIA; k > c -> Side.KGB; else -> null }
        return state.copy(step = Step.GAME_OVER, pending = emptyList(), activePlayer = null, outcome = Outcome(winner, reason, sc))
            .log(LogType.GAME_OVER, side = winner, values = listOf(c, k, reason.ordinal))
    }

    // ------------------------------------------------------------------ helpers

    companion object {
        const val MEDIA_TARGET = "__deck_top__"

        fun isPermutation(a: List<String>, b: List<String>) = a.size == b.size && a.sorted() == b.sorted()

        fun permutations(list: List<String>): List<List<String>> {
            if (list.size <= 1) return listOf(list)
            return list.flatMap { head -> permutations(list - head).map { listOf(head) + it } }
        }
    }
}

internal fun GameState.updateSide(side: Side, f: (SideState) -> SideState): GameState =
    copy(sides = sides + (side to f(sides.getValue(side))))

internal fun GameState.appendLog(
    type: LogType,
    side: Side? = null,
    cards: List<String> = emptyList(),
    values: List<Int> = emptyList(),
    visibleTo: Side? = null,
): GameState = copy(log = log + LogEntry(round, type, side, cards, values, visibleTo))
