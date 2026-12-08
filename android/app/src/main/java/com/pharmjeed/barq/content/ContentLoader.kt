package com.pharmjeed.barq.content

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Json used for every content file: unknown keys ignored, missing optional fields take their defaults. */
val ContentJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** The four absolute commands of a path step (§2.4). Geometry is screen geometry, never mirrored. */
val PATH_DIRS: List<String> = listOf("up", "down", "left", "right")

/** Path palette: command names; defaults to all four arrows (engine.py: `s.get("palette", list(DIRS))`). */
fun Step.pathPalette(): List<String> {
    val p = palette ?: return PATH_DIRS
    if (p !is JsonArray) return PATH_DIRS
    return p.mapNotNull { el -> (el as? JsonPrimitive)?.takeIf { it.isString }?.content }
}

/** Sequence palette: tokens (unlimited copies in palette mode). */
fun Step.tokenPalette(): List<Token> {
    val p = palette ?: return emptyList()
    if (p !is JsonArray) return emptyList()
    return p.mapNotNull { el ->
        if (el is JsonObject) {
            try {
                ContentJson.decodeFromJsonElement(Token.serializer(), el)
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
    }
}

/** Path actor (an emoji string) or the emoji of an experiment actor token. */
fun Step.actorEmoji(): String? {
    val a = actor ?: return null
    if (a is JsonPrimitive && a.isString) return a.content
    if (a is JsonObject) return actorToken()?.emoji
    return null
}

/** Experiment actor token (a path actor string becomes an emoji token). */
fun Step.actorToken(): Token? {
    val a = actor ?: return null
    if (a is JsonObject) {
        return try {
            ContentJson.decodeFromJsonElement(Token.serializer(), a)
        } catch (e: Exception) {
            null
        }
    }
    if (a is JsonPrimitive && a.isString) return Token(id = "actor", emoji = a.content)
    return null
}

/** Loaded content: the index plus every journey file listed in it (missing or broken files are skipped). */
class Content(val index: ContentIndex, val journeys: List<JourneyFile>) {
    val journeyById: Map<String, JourneyFile> = journeys.associateBy { it.journey.id }
    val gameById: Map<String, Game> = journeys.flatMap { it.games }.associateBy { it.id }
    val levelById: Map<String, Level> = journeys.flatMap { j -> j.games.flatMap { it.levels } }.associateBy { it.id }
    private val gameOfLevelMap: Map<String, Game> =
        journeys.flatMap { j -> j.games.flatMap { g -> g.levels.map { it.id to g } } }.toMap()
    private val journeyOfGameMap: Map<String, Journey> =
        journeys.flatMap { j -> j.games.map { it.id to j.journey } }.toMap()
    private val characterMap: Map<String, CharacterInfo> = index.characters.associateBy { it.id }

    /** All journey ids in story order (from index.json, even when a file is missing). */
    val journeyOrder: List<String> get() = index.journeys

    fun gameOfLevel(levelId: String): Game? = gameOfLevelMap[levelId]
    fun journeyOfGame(gameId: String): Journey? = journeyOfGameMap[gameId]
    fun journeyOfLevel(levelId: String): Journey? = gameOfLevel(levelId)?.let { journeyOfGame(it.id) }
    fun character(id: String?): CharacterInfo? = if (id == null) null else characterMap[id]
    fun journey(id: String): Journey? = journeyById[id]?.journey
}

object ContentLoader {
    fun parseIndex(text: String): ContentIndex = ContentJson.decodeFromString(ContentIndex.serializer(), text)

    fun parseJourney(text: String): JourneyFile = ContentJson.decodeFromString(JourneyFile.serializer(), text)

    /**
     * Loads index.json then every journeys/<id>.json listed in it. [read] returns a file's text by its path
     * relative to the content root, or null when it does not exist. A journey file that cannot be read or
     * decoded is skipped (the app keeps working with the others).
     */
    fun load(read: (String) -> String?): Content {
        val indexText = read("index.json") ?: throw IllegalStateException("content/index.json is missing")
        val index = parseIndex(indexText)
        val journeys = index.journeys.mapNotNull { id ->
            val text = read("journeys/$id.json")
            if (text == null) {
                null
            } else {
                try {
                    parseJourney(text)
                } catch (e: Exception) {
                    null
                }
            }
        }
        return Content(index, journeys)
    }
}
