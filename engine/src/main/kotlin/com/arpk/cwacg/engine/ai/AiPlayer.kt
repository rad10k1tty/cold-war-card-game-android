package com.arpk.cwacg.engine.ai

import com.arpk.cwacg.core.model.AgentRole
import com.arpk.cwacg.core.model.Catalog
import com.arpk.cwacg.core.model.Category
import com.arpk.cwacg.core.model.Difficulty
import com.arpk.cwacg.core.model.Side
import com.arpk.cwacg.engine.AgentStatus
import com.arpk.cwacg.engine.GameAction
import com.arpk.cwacg.engine.GameEngine
import com.arpk.cwacg.engine.GameState
import com.arpk.cwacg.engine.MediaChoice
import com.arpk.cwacg.engine.PendingDecision
import com.arpk.cwacg.engine.PendingKind
import com.arpk.cwacg.engine.PlayerView
import com.arpk.cwacg.engine.Rng
import com.arpk.cwacg.engine.Step
import com.arpk.cwacg.engine.Transition

/**
 * Computer opponent. Works exclusively from a [PlayerView] (no access to hidden cards, the real
 * agent choice or the RNG seed) plus the list of legal commands, i.e. the same API as a human.
 *
 *  - EASY: weighted random choice among legal actions with basic sanity rules;
 *  - NORMAL: Monte-Carlo evaluation over sampled hidden information, short time budget;
 *  - HARD: same search with a larger budget and a smarter rollout policy.
 *
 * Difficulty never alters deck order or rules.
 */
class AiPlayer(
    private val catalog: Catalog,
    val difficulty: Difficulty,
    seed: Long,
    private val timeBudgetMs: Long = when (difficulty) {
        Difficulty.EASY -> 0L
        Difficulty.NORMAL -> 350L
        Difficulty.HARD -> 1800L
    },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val rng = Rng(seed)
    private val simEngine = GameEngine(catalog, logging = false)
    private val determinizer = Determinizer(catalog)

    /** Returns one of [legal]. [isCancelled] lets the caller abort a long search (fallback: legal action). */
    fun chooseAction(view: PlayerView, legal: List<GameAction>, isCancelled: () -> Boolean = { false }): GameAction {
        require(legal.isNotEmpty()) { "No legal actions" }
        if (legal.size == 1) return legal.first()
        val kind = view.current?.kind
        return when (kind) {
            PendingKind.ROUND_REVIEW -> legal.first()
            PendingKind.NOBEL -> heuristicNobel(view, legal)
            PendingKind.DOUBLE_AGENT_LEAVE -> heuristicDoubleAgent(legal)
            PendingKind.OLYMPIC -> heuristicOlympic(view, legal)
            PendingKind.SPACE_RACE -> heuristicSpaceRace(view, legal)
            PendingKind.ANALYST_REORDER -> heuristicAnalyst(view, legal)
            else -> when (difficulty) {
                Difficulty.EASY -> easy(view, legal)
                else -> monteCarlo(view, legal, isCancelled)
            }
        }
    }

    // ---------------------------------------------------------------- easy

    private fun easy(view: PlayerView, legal: List<GameAction>): GameAction {
        val weights = legal.map { a -> easyWeight(view, a) }
        val total = weights.sum()
        var r = rng.nextDouble() * total
        for (i in legal.indices) {
            r -= weights[i]
            if (r <= 0) return legal[i]
        }
        return legal.last()
    }

    private fun easyWeight(view: PlayerView, a: GameAction): Double {
        val me = view.viewer
        val obj = view.objectiveId?.let { catalog.objective(it) } ?: return 1.0
        val mine = view.influence.getValue(me)
        return when (a) {
            is GameAction.Recruit -> if (mine < obj.stability - 2) 4.0 else 0.6
            is GameAction.Pass -> if (mine in (obj.stability - 3)..obj.stability) 3.0 else 0.4
            is GameAction.Activate -> 1.5
            is GameAction.AssignAgent -> 1.0
            is GameAction.MediaDecision -> if (a.choice == MediaChoice.RECRUIT) 2.0 else 1.0
            else -> 1.0
        }
    }

    // ---------------------------------------------------------------- Monte Carlo

    private fun monteCarlo(view: PlayerView, legal: List<GameAction>, isCancelled: () -> Boolean): GameAction {
        val me = view.viewer
        val start = clock()
        val totals = DoubleArray(legal.size)
        val counts = IntArray(legal.size)
        val minPerAction = if (difficulty == Difficulty.HARD) 24 else 8
        val maxIterations = legal.size * (if (difficulty == Difficulty.HARD) 400 else 60)
        var iteration = 0
        while (iteration < maxIterations) {
            if (isCancelled()) break
            val enough = counts.all { it >= minPerAction }
            if (enough && clock() - start > timeBudgetMs) break
            val i = iteration % legal.size
            iteration++
            val sampled = determinizer.sample(view, rng)
            val t = simEngine.reduce(sampled, legal[i])
            val value = if (t is Transition.Accepted) rollout(t.state, me, view.round) else -1000.0
            totals[i] += value
            counts[i]++
        }
        var best = 0
        var bestValue = Double.NEGATIVE_INFINITY
        for (i in legal.indices) {
            if (counts[i] == 0) continue
            val v = totals[i] / counts[i] + rng.nextDouble() * 1e-6
            if (v > bestValue) { bestValue = v; best = i }
        }
        return legal[best]
    }

    /** Plays the rest of the current round with a fast policy and evaluates it for [me]. */
    private fun rollout(start: GameState, me: Side, round: Int): Double {
        var s = start
        var steps = 0
        while (s.step != Step.GAME_OVER && s.round == round && steps < 160) {
            val p = s.current ?: break
            val actor = p.owner ?: me
            val legal = simEngine.legalActions(s, actor)
            if (legal.isEmpty()) break
            val a = rolloutPolicy(s, actor, p, legal)
            s = (simEngine.reduce(s, a) as? Transition.Accepted)?.state ?: break
            steps++
        }
        return evaluate(s, me)
    }

    private fun evaluate(s: GameState, me: Side): Double {
        val outcome = s.outcome
        if (outcome != null) return when (outcome.winner) { me -> 1000.0; null -> 0.0; else -> -1000.0 }
        val myScore = simEngine.score(s, me)
        val oppScore = simEngine.score(s, me.opponent)
        fun agentValue(side: Side): Double = s.side(side).agents.entries.sumOf { (id, st) ->
            val w = when (catalog.agent(id).role) {
                AgentRole.DIRECTOR -> 5.0; AgentRole.ASSASSIN -> 4.0; AgentRole.MASTER_SPY -> 3.0
                AgentRole.DOUBLE_AGENT -> 3.0; AgentRole.ANALYST -> 2.0; AgentRole.DEPUTY_DIRECTOR -> 2.5
            }
            when (st) { AgentStatus.TERMINATED -> -w; AgentStatus.LEAVE -> -0.3 * w; else -> 0.0 }
        }
        val proximity = if (myScore >= 80) 0.1 * (myScore - 80) else 0.0
        return (myScore - oppScore) + agentValue(me) - agentValue(me.opponent) + proximity
    }

    private fun rolloutPolicy(s: GameState, actor: Side, p: PendingDecision, legal: List<GameAction>): GameAction {
        return when (p) {
            is PendingDecision.InfluenceTurn -> influencePolicy(s, actor, legal)
            is PendingDecision.ChooseAgent -> rng.pick(legal)
            is PendingDecision.MediaInspect -> {
                val obj = simEngine.objective(s)!!
                val mine = simEngine.influence(s, actor)
                val inf = catalog.group(p.cardId).influence
                val recruit = legal.firstOrNull { it is GameAction.MediaDecision && it.choice == MediaChoice.RECRUIT }
                if (recruit != null && mine + inf <= obj.stability) recruit
                else legal.first { it is GameAction.MediaDecision && it.choice == MediaChoice.DISCARD }
            }
            is PendingDecision.NobelOption -> legal.first { it is GameAction.NobelDecision && it.use }
            else -> legal.first()
        }
    }

    private fun influencePolicy(s: GameState, actor: Side, legal: List<GameAction>): GameAction {
        val obj = simEngine.objective(s)!!
        val mine = simEngine.influence(s, actor)
        val theirs = simEngine.influence(s, actor.opponent)
        val smart = difficulty == Difficulty.HARD || rng.nextDouble() < 0.5
        if (smart) {
            // one-ply greedy on a cheap static evaluation, with exploration
            if (rng.nextDouble() < 0.15) return rng.pick(legal)
            var best = legal.first()
            var bestV = Double.NEGATIVE_INFINITY
            for (a in legal) {
                val v = staticValue(s, actor, a, obj.stability, mine, theirs) + rng.nextDouble() * 0.5
                if (v > bestV) { bestV = v; best = a }
            }
            return best
        }
        val recruit = legal.firstOrNull { it is GameAction.Recruit }
        val pass = legal.firstOrNull { it is GameAction.Pass }
        return when {
            recruit != null && mine <= obj.stability - 4 && rng.nextDouble() < 0.8 -> recruit
            pass != null && mine <= obj.stability && mine > theirs && rng.nextDouble() < 0.7 -> pass
            else -> rng.pick(legal)
        }
    }

    private fun staticValue(s: GameState, actor: Side, a: GameAction, stab: Int, mine: Int, theirs: Int): Double {
        fun score(m: Int, t: Int): Double {
            val myOk = m <= stab
            val theirOk = t <= stab
            return when {
                !myOk && !theirOk -> -2.0
                !myOk -> -8.0 - (m - stab)
                !theirOk -> 8.0
                else -> (m - t).toDouble().coerceIn(-6.0, 6.0) + m * 0.2
            }
        }
        return when (a) {
            is GameAction.Pass -> score(mine, theirs) - 0.4
            is GameAction.Recruit -> score(mine + 3, theirs) - 0.2 // expected average draw
            is GameAction.Activate -> {
                val target = a.targetId?.let { catalog.group(it) }
                val owner = a.targetId?.let { simEngine.ownerOfGroup(s, it) }
                when (catalog.group(a.groupId).category) {
                    Category.MILITARY -> if (owner == actor) score(mine - target!!.influence, theirs) else score(mine, theirs - target!!.influence)
                    Category.POLITICAL -> if (owner == actor) score(mine - target!!.influence, theirs + target.influence) else score(mine + target!!.influence, theirs - target.influence)
                    Category.ECONOMIC -> score(mine, theirs) - 0.6
                    Category.MEDIA -> score(mine + 2, theirs) - 0.1
                }
            }
            is GameAction.UseNuclearEscalation -> {
                val mil = a.discardOrder.groupBy { simEngine.ownerOfGroup(s, it) }
                score(mine - (mil[actor]?.sumOf { catalog.group(it).influence } ?: 0), theirs - (mil[actor.opponent]?.sumOf { catalog.group(it).influence } ?: 0)) - 3.0
            }
            is GameAction.UseLiveBenefit -> score(mine + catalog.group(s.groupDiscard.last()).influence, theirs) - 3.0
            is GameAction.UseSummitMeeting -> -5.0
            else -> 0.0
        }
    }

    // ---------------------------------------------------------------- heuristics for rare decisions

    private fun heuristicNobel(view: PlayerView, legal: List<GameAction>): GameAction {
        val myScore = view.scores.getValue(view.viewer)
        val use = myScore < 90 || difficulty == Difficulty.EASY
        return legal.first { it is GameAction.NobelDecision && it.use == use }
    }

    private fun heuristicDoubleAgent(legal: List<GameAction>): GameAction =
        legal.maxBy { a -> (a as GameAction.DoubleAgentLeave).let { priority(catalog.agent(it.agentId).role) } }

    private fun priority(role: AgentRole) = when (role) {
        AgentRole.DIRECTOR -> 6; AgentRole.ASSASSIN -> 5; AgentRole.MASTER_SPY -> 4
        AgentRole.DOUBLE_AGENT -> 3; AgentRole.ANALYST -> 2; AgentRole.DEPUTY_DIRECTOR -> 1
    }

    private fun heuristicOlympic(view: PlayerView, legal: List<GameAction>): GameAction {
        val myScore = view.scores.getValue(view.viewer)
        val options = legal.filterIsInstance<GameAction.OlympicDecision>().filter { it.agentId != null }
        val best = options.maxByOrNull { priority(catalog.agent(it.agentId!!).role) }
        val worth = best != null && priority(catalog.agent(best.agentId!!).role) >= 4 && myScore < 90
        return if (worth) best!! else legal.first { it is GameAction.OlympicDecision && it.agentId == null }
    }

    private fun heuristicSpaceRace(view: PlayerView, legal: List<GameAction>): GameAction {
        val me = view.viewer
        val behind = view.scores.getValue(me) < view.scores.getValue(me.opponent)
        val decline = legal.first { it is GameAction.SpaceRaceDecision && it.order == null }
        if (!behind || difficulty == Difficulty.EASY) return decline
        return legal.filterIsInstance<GameAction.SpaceRaceDecision>().filter { it.order != null }
            .maxByOrNull { d -> d.order!!.firstOrNull()?.let { catalog.objective(it).vp } ?: 0 } ?: decline
    }

    private fun heuristicAnalyst(view: PlayerView, legal: List<GameAction>): GameAction {
        // The balance holder chooses who goes first; if that is us we will likely recruit first.
        val wantHighFirst = view.balanceHolder == view.viewer
        return legal.filterIsInstance<GameAction.ReorderGroups>().maxBy { a ->
            val top = catalog.group(a.order.first()).influence
            if (wantHighFirst) top else -top
        }
    }
}
