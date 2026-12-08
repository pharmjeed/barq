package com.pharmjeed.barq.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// The whole content schema of docs/ENGINE-SPEC.md §1–§2. Every field has a default so that missing optional
// fields are tolerated; unknown keys are ignored by the Json configuration in ContentLoader.

@Serializable
data class ContentIndex(
    val version: String = "",
    val journeys: List<String> = emptyList(),
    val characters: List<CharacterInfo> = emptyList(),
    val playable: List<String> = emptyList(),
    val intro: StoryLines? = null,
    val finale: StoryLines? = null,
    val homeActivities: List<HomeActivity> = emptyList(),
)

@Serializable
data class CharacterInfo(
    val id: String = "",
    val name: String = "",
    val role: String = "",
    val about: String = "",
    val image: String = "",
    val color: String = "#F2B33D",
)

@Serializable
data class StoryLines(val lines: List<StoryLine> = emptyList())

@Serializable
data class StoryLine(val text: String = "", val character: String = "barq")

@Serializable
data class HomeActivity(
    val axis: String = "",
    val journeys: List<String> = emptyList(),
    val title: String = "",
    val steps: String = "",
)

@Serializable
data class JourneyFile(
    val journey: Journey = Journey(),
    val games: List<Game> = emptyList(),
)

@Serializable
data class Journey(
    val id: String = "",
    val number: Int = 0,
    val title: String = "",
    val guides: List<String> = emptyList(),
    val color: String = "#C88912",
    val icon: String = "",
    val story: String = "",
    val skillSummary: String = "",
    val origin: String = "",
)

@Serializable
data class Game(
    val id: String = "",
    val journeyId: String = "",
    val number: Int = 0,
    val title: String = "",
    val skill: String = "",
    val icon: String = "",
    val summary: String = "",
    val origin: String = "",
    val ideaStatus: String = "",
    val levels: List<Level> = emptyList(),
)

@Serializable
data class Level(
    val id: String = "",
    val number: Int = 0,
    val title: String = "",
    val source: String = "",
    val steps: List<Step> = emptyList(),
    val success: String = "",
    val fixtureStatus: String = "",
    val adaptation: String? = null,
)

/** §1.5 — a visual item. */
@Serializable
data class Token(
    val id: String = "",
    val emoji: String? = null,
    val shape: String? = null,
    val color: String? = null,
    val label: String? = null,
    val value: Double? = null,
    val tags: List<String> = emptyList(),
    val say: String? = null,
    val size: Double? = null,
    val distractor: Boolean = false,
)

/** §1.6 */
@Serializable
data class Matcher(
    val any: Boolean? = null,
    val ids: List<String>? = null,
    val tags: List<String>? = null,
    val anyTags: List<String>? = null,
    val value: Double? = null,
)

/** §1.7 */
@Serializable
data class Sound(
    val say: String? = null,
    val beeps: List<Beep> = emptyList(),
)

@Serializable
data class Beep(
    val f: Double? = null,
    val ms: Double? = null,
    val v: Double? = null,
    val rest: Double? = null,
)

@Serializable
data class Scene(val emoji: String? = null, val caption: String? = null)

@Serializable
data class LegendItem(val left: Token? = null, val right: Token? = null)

@Serializable
data class PlaceBoard(
    val rows: Int = 0,
    val cols: Int = 0,
    val axis: String? = null,
    val cells: List<BoardCell> = emptyList(),
)

@Serializable
data class BoardCell(
    val r: Int = 0,
    val c: Int = 0,
    val color: String? = null,
    val token: Token? = null,
)

@Serializable
data class Slot(
    val id: String = "",
    val r: Int = 0,
    val c: Int = 0,
    val accepts: Matcher? = null,
    val capacity: Int = 1,
    val label: String? = null,
    val color: String? = null,
    val required: Boolean = true,
    val fillTo: Int? = null,
)

/** `fixed` entries: place uses `slot`, sequence uses `index`. */
@Serializable
data class FixedItem(
    val slot: String? = null,
    val index: Int? = null,
    val token: Token = Token(),
)

@Serializable
data class RunSpec(val label: String? = null, val actor: String? = null)

@Serializable
data class Cell(val r: Int = 0, val c: Int = 0)

@Serializable
data class Prompt(
    val say: String? = null,
    val sound: Sound? = null,
    val tokens: List<Token> = emptyList(),
)

@Serializable
data class Option(
    val id: String = "",
    val token: Token? = null,
    val say: String? = null,
    val sound: Sound? = null,
    val reveal: String? = null,
    val value: Double? = null,
)

@Serializable
data class TapItem(
    val id: String = "",
    val states: List<Token> = emptyList(),
    val start: Int = 0,
    val r: Int = 0,
    val c: Int = 0,
    val locked: Boolean = false,
)

@Serializable
data class ExpSetting(
    val id: String = "",
    val token: Token? = null,
    val label: String? = null,
    val outcome: Double = 0.0,
)

@Serializable
data class Zone(val from: Double = 0.0, val to: Double = 0.0, val label: String? = null)

@Serializable
data class Category(val value: Double = 0.0, val label: String? = null, val token: Token? = null)

@Serializable
data class Scale(
    val kind: String = "line",
    val min: Double = 0.0,
    val max: Double = 10.0,
    val zone: Zone? = null,
    val categories: List<Category> = emptyList(),
)

@Serializable
data class CountState(val state: Int = 0, @SerialName("equals") val count: Int = 0)

/** Union of the goal shapes of every step type (§2). */
@Serializable
data class Goal(
    // balance
    val equal: Boolean? = null,
    val left: Int? = null,
    val right: Int? = null,
    // place
    val type: String? = null,
    val slot: String? = null,
    @SerialName("equals") val target: Double? = null,
    // sequence
    val orders: List<List<String>>? = null,
    val ascending: String? = null,
    val descending: String? = null,
    // tap
    val states: Map<String, Int>? = null,
    val countState: CountState? = null,
    // experiment
    val zone: Boolean? = null,
    val tryAll: Boolean? = null,
    val setting: String? = null,
)

/**
 * One step (§1.4) with the type-specific fields of every type. `palette` and `actor` change shape with the
 * type (path palette = command names, sequence palette = tokens; path actor = emoji, experiment actor = token),
 * so they stay raw JSON and are read through the helpers in StepFields.kt.
 */
@Serializable
data class Step(
    val type: String = "",
    val say: String = "",
    val graded: Boolean = true,
    val scene: Scene? = null,
    val legend: List<LegendItem> = emptyList(),
    val hints: List<String> = emptyList(),
    val solution: List<JsonObject> = emptyList(),
    // balance
    val left: Int = 0,
    val right: Int = 0,
    val item: Token? = null,
    val allow: List<String> = emptyList(),
    val goal: Goal? = null,
    val creature: String? = null,
    // place
    val layout: String? = null,
    val board: PlaceBoard? = null,
    val slots: List<Slot> = emptyList(),
    val fixed: List<FixedItem> = emptyList(),
    val tray: List<Token> = emptyList(),
    // sequence
    val length: Int = 0,
    val mode: String? = null,
    val palette: JsonElement? = null,
    val run: RunSpec? = null,
    // path
    val rows: Int = 0,
    val cols: Int = 0,
    val start: Cell? = null,
    val target: Cell? = null,
    val walls: List<Cell> = emptyList(),
    val checkpoints: List<Cell> = emptyList(),
    val actor: JsonElement? = null,
    val targetToken: Token? = null,
    val maxCommands: Int? = null,
    val program: List<String> = emptyList(),
    val stepButton: Boolean = false,
    // choose
    val prompt: Prompt? = null,
    val options: List<Option> = emptyList(),
    val answer: List<String> = emptyList(),
    val multi: Boolean = false,
    val compareWith: String? = null,
    // tap
    val items: List<TapItem> = emptyList(),
    // experiment
    val settings: List<ExpSetting> = emptyList(),
    val scale: Scale? = null,
)
