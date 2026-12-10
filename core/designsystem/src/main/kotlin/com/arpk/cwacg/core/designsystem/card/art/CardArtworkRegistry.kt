package com.arpk.cwacg.core.designsystem.card.art

import com.arpk.cwacg.core.designsystem.card.art.generated.generatedSceneFactories

/**
 * Exhaustive ID -> Kotlin renderer table for the 57 v7 scenes. There is deliberately no
 * generic fallback: an unknown ID is a programming error (verified by unit tests).
 * Built scenes are kept in a small bounded LRU cache.
 */
object CardArtworkRegistry {
    private const val MAX_CACHED = 24

    val ids: Set<String> get() = generatedSceneFactories.keys

    private val cache = object : LinkedHashMap<String, VectorScene>(MAX_CACHED, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, VectorScene>?): Boolean = size > MAX_CACHED
    }

    fun has(id: String): Boolean = id in generatedSceneFactories

    fun scene(id: String): VectorScene = synchronized(cache) {
        cache.getOrPut(id) {
            val factory = generatedSceneFactories[id] ?: throw IllegalArgumentException("No artwork renderer for card '$id'")
            factory()
        }
    }

    fun cachedCount(): Int = synchronized(cache) { cache.size }
}
