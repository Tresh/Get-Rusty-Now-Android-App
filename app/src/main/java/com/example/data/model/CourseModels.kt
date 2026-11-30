package com.example.data.model

data class LessonChallenge(
    val title: String,
    val prompt: String,
    val starter: String,
    val harness: String,
    val expected: String,
    val hint: String? = null,
)

data class LessonTask(
    val goal: String,
    val why: String,
    val estMinutes: Int,
    val steps: List<String>,
    val checklist: List<String>,
)

data class LessonMeta(
    val concepts: List<String>,
    val task: LessonTask,
    val challenge: LessonChallenge? = null,
)

data class Lesson(
    val position: Int,
    val youtubeId: String,
    val title: String,
    val durationSec: Int,
    val meta: LessonMeta? = null,
)

data class CourseModule(
    val n: Int,
    val title: String,
    val blurb: String,
    val positions: List<Int>,
)

data class CourseCatalog(
    val modules: List<CourseModule>,
    val lessons: List<Lesson>,
) {
    val lessonsByPosition: Map<Int, Lesson> = lessons.associateBy { it.position }
}

data class CondensedSection(
    val heading: String? = null,
    val paragraphs: List<String>,
    val code: String? = null,
    val codeCaption: String? = null,
    val tip: String? = null,
)

data class CondensedChapter(
    val slug: String,
    val n: Int,
    val title: String,
    val minutes: Int,
    val blurb: String,
    val sections: List<CondensedSection>,
)

data class CondensedModule(
    val n: Int,
    val title: String,
    val blurb: String,
    val chapters: List<CondensedChapter>,
)

data class FullChapter(
    val slug: String,
    val file: String,
    val chapter: Int,
    val section: Int,
    val title: String,
    val condensedSlug: String? = null,
)

data class FullModule(
    val n: Int,
    val title: String,
    val blurb: String,
    val chapters: List<FullChapter>,
)

enum class RustlingsMode {
    COMPILES,
    TEST,
    EXTERNAL;

    companion object {
        fun fromWire(value: String): RustlingsMode = when (value.lowercase()) {
            "test" -> TEST
            "external" -> EXTERNAL
            else -> COMPILES
        }
    }
}

data class RustlingsExercise(
    val slug: String,
    val file: String,
    val title: String,
    val mode: RustlingsMode,
)

data class RustlingsModule(
    val n: Int,
    val dir: String,
    val title: String,
    val blurb: String,
    val exercises: List<RustlingsExercise>,
)

data class RunResult(
    val success: Boolean,
    val stdout: String,
    val stderr: String,
    val offlineError: Boolean = false,
)

data class ChallengeRunResult(
    val passed: Boolean,
    val compiled: Boolean,
    val stdout: String,
    val stderr: String,
    val expected: String,
    val offlineError: Boolean = false,
)

data class RustlingsRunResult(
    val passed: Boolean,
    val compiled: Boolean,
    val stdout: String,
    val stderr: String,
    val mode: RustlingsMode,
    val offlineError: Boolean = false,
)

data class PlaygroundExample(
    val id: String,
    val title: String,
    val subtitle: String,
    val code: String,
)

object PlaygroundExamples {
    val items = listOf(
        PlaygroundExample(
            id = "hello",
            title = "Hello, Crab",
            subtitle = "Ownership & formatting basics",
            code = """
fn main() {
    let language = "Rust";
    let editions = [2015, 2018, 2021, 2024];
    println!("Learning {language} across {} editions!", editions.len());
    for (idx, ed) in editions.iter().enumerate() {
        println!("  #{idx}: Rust {ed}");
    }
}
            """.trimIndent(),
        ),
        PlaygroundExample(
            id = "ownership",
            title = "Borrow Checker",
            subtitle = "Move vs immutable borrow",
            code = """
fn main() {
    let mut name = String::from("Ferris");
    greet(&name);
    exclaim(&mut name);
    println!("Updated: {name}");
}

fn greet(who: &str) {
    println!("Hello, {who}!");
}

fn exclaim(who: &mut String) {
    who.push('!');
}
            """.trimIndent(),
        ),
        PlaygroundExample(
            id = "enums",
            title = "Enums & Match",
            subtitle = "Result error handling",
            code = """
#[derive(Debug)]
enum ParseError {
    Empty,
    NotPositive(i32),
}

fn parse_positive(input: &str) -> Result<i32, ParseError> {
    if input.trim().is_empty() {
        return Err(ParseError::Empty);
    }
    let val: i32 = input.trim().parse().unwrap_or(0);
    if val <= 0 {
        Err(ParseError::NotPositive(val))
    } else {
        Ok(val)
    }
}

fn main() {
    for sample in ["42", "0", ""] {
        println!("{sample:?} -> {:?}", parse_positive(sample));
    }
}
            """.trimIndent(),
        ),
        PlaygroundExample(
            id = "iterators",
            title = "Iterators & Closures",
            subtitle = "Zero-cost pipelines",
            code = """
fn main() {
    let scores = [12, 5, 19, 24, 8, 31];
    let top_sum: i32 = scores
        .iter()
        .copied()
        .filter(|&s| s >= 10)
        .map(|s| s * 2)
        .sum();
    println!("Doubled >=10 sum: {top_sum}");
}
            """.trimIndent(),
        ),
    )
}

fun formatDuration(seconds: Int): String {
    val total = seconds.coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return "%d:%02d".format(mins, secs)
}

fun formatTotalHours(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}
