package com.example.data.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.model.CondensedChapter
import com.example.data.model.CondensedModule
import com.example.data.model.CondensedSection
import com.example.data.model.CourseCatalog
import com.example.data.model.CourseModule
import com.example.data.model.FullChapter
import com.example.data.model.FullModule
import com.example.data.model.Lesson
import com.example.data.model.LessonChallenge
import com.example.data.model.LessonMeta
import com.example.data.model.LessonTask
import com.example.data.model.RustlingsExercise
import com.example.data.model.RustlingsMode
import com.example.data.model.RustlingsModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BundledCatalogLoader(private val context: Context) {

    @Volatile
    private var cachedCourse: CourseCatalog? = null

    @Volatile
    private var cachedCondensedBook: List<CondensedModule>? = null

    @Volatile
    private var cachedFullBook: List<FullModule>? = null

    @Volatile
    private var cachedRustlings: List<RustlingsModule>? = null

    suspend fun loadCourseCatalog(): CourseCatalog = withContext(Dispatchers.IO) {
        cachedCourse?.let { return@withContext it }
        val json = readAssetText("data/course_data.json")
        val root = JSONObject(json)

        val modulesArr = root.getJSONArray("modules")
        val modules = buildList(modulesArr.length()) {
            for (i in 0 until modulesArr.length()) {
                val obj = modulesArr.getJSONObject(i)
                add(
                    CourseModule(
                        n = obj.getInt("n"),
                        title = obj.getString("title"),
                        blurb = obj.getString("blurb"),
                        positions = obj.getJSONArray("positions").toIntList(),
                    )
                )
            }
        }

        val lessonsArr = root.getJSONArray("lessons")
        val lessons = buildList(lessonsArr.length()) {
            for (i in 0 until lessonsArr.length()) {
                val obj = lessonsArr.getJSONObject(i)
                val metaObj = obj.optJSONObject("meta")
                val meta = metaObj?.let { parseLessonMeta(it) }
                add(
                    Lesson(
                        position = obj.getInt("position"),
                        youtubeId = obj.getString("youtubeId"),
                        title = obj.getString("title"),
                        durationSec = obj.getInt("durationSec"),
                        meta = meta,
                    )
                )
            }
        }

        CourseCatalog(modules = modules, lessons = lessons).also { cachedCourse = it }
    }

    suspend fun loadCondensedBook(): List<CondensedModule> = withContext(Dispatchers.IO) {
        cachedCondensedBook?.let { return@withContext it }
        val arr = JSONArray(readAssetText("data/book_condensed.json"))
        val list = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val chArr = m.getJSONArray("chapters")
                val chapters = buildList(chArr.length()) {
                    for (j in 0 until chArr.length()) {
                        val c = chArr.getJSONObject(j)
                        val secArr = c.getJSONArray("sections")
                        val sections = buildList(secArr.length()) {
                            for (k in 0 until secArr.length()) {
                                val s = secArr.getJSONObject(k)
                                add(
                                    CondensedSection(
                                        heading = s.optNullableString("heading"),
                                        paragraphs = s.getJSONArray("paragraphs").toStringList(),
                                        code = s.optNullableString("code"),
                                        codeCaption = s.optNullableString("codeCaption"),
                                        tip = s.optNullableString("tip"),
                                    )
                                )
                            }
                        }
                        add(
                            CondensedChapter(
                                slug = c.getString("slug"),
                                n = c.getInt("n"),
                                title = c.getString("title"),
                                minutes = c.getInt("minutes"),
                                blurb = c.getString("blurb"),
                                sections = sections,
                            )
                        )
                    }
                }
                add(
                    CondensedModule(
                        n = m.getInt("n"),
                        title = m.getString("title"),
                        blurb = m.getString("blurb"),
                        chapters = chapters,
                    )
                )
            }
        }
        list.also { cachedCondensedBook = it }
    }

    suspend fun loadFullBook(): List<FullModule> = withContext(Dispatchers.IO) {
        cachedFullBook?.let { return@withContext it }
        val arr = JSONArray(readAssetText("data/book_full.json"))
        val list = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val chArr = m.getJSONArray("chapters")
                val chapters = buildList(chArr.length()) {
                    for (j in 0 until chArr.length()) {
                        val c = chArr.getJSONObject(j)
                        add(
                            FullChapter(
                                slug = c.getString("slug"),
                                file = c.getString("file"),
                                chapter = c.getInt("chapter"),
                                section = c.getInt("section"),
                                title = c.getString("title"),
                                condensedSlug = c.optNullableString("condensedSlug"),
                            )
                        )
                    }
                }
                add(
                    FullModule(
                        n = m.getInt("n"),
                        title = m.getString("title"),
                        blurb = m.getString("blurb"),
                        chapters = chapters,
                    )
                )
            }
        }
        list.also { cachedFullBook = it }
    }

    suspend fun loadRustlingsManifest(): List<RustlingsModule> = withContext(Dispatchers.IO) {
        cachedRustlings?.let { return@withContext it }
        val arr = JSONArray(readAssetText("data/rustlings_manifest.json"))
        val list = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val exArr = m.getJSONArray("exercises")
                val exercises = buildList(exArr.length()) {
                    for (j in 0 until exArr.length()) {
                        val e = exArr.getJSONObject(j)
                        add(
                            RustlingsExercise(
                                slug = e.getString("slug"),
                                file = e.getString("file"),
                                title = e.getString("title"),
                                mode = RustlingsMode.fromWire(e.getString("mode")),
                            )
                        )
                    }
                }
                add(
                    RustlingsModule(
                        n = m.getInt("n"),
                        dir = m.getString("dir"),
                        title = m.getString("title"),
                        blurb = m.getString("blurb"),
                        exercises = exercises,
                    )
                )
            }
        }
        list.also { cachedRustlings = it }
    }

    suspend fun readBookMarkdown(fileBase: String): String = withContext(Dispatchers.IO) {
        runCatching { readAssetText("book/$fileBase.md") }.getOrElse { "" }
    }

    suspend fun readRustlingsExerciseSource(moduleDir: String, fileName: String): String =
        withContext(Dispatchers.IO) {
            runCatching { readAssetText("rustlings/exercises/exercises/$moduleDir/$fileName") }
                .getOrElse { "// Exercise source not found in bundled assets." }
        }

    suspend fun readModuleReadme(moduleDir: String): String = withContext(Dispatchers.IO) {
        runCatching { readAssetText("rustlings/exercises/exercises/$moduleDir/README.md") }
            .getOrElse { "" }
    }

    suspend fun loadBookImageBitmap(relativeSrc: String): Bitmap? = withContext(Dispatchers.IO) {
        val clean = relativeSrc.removePrefix("./").removePrefix("/")
        runCatching {
            context.assets.open("book/$clean").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    suspend fun readBookSvgText(relativeSrc: String): String? = withContext(Dispatchers.IO) {
        val clean = relativeSrc.removePrefix("./").removePrefix("/")
        runCatching { readAssetText("book/$clean") }.getOrNull()
    }

    suspend fun collectAllIncludePaths(): List<String> = withContext(Dispatchers.IO) {
        val full = loadFullBook()
        val re = Regex("""\{\{#(?:rustdoc_include|include|playground)\s+([^}:]+?)(?::[\w:-]+)?\s*\}\}""")
        val paths = linkedSetOf<String>()
        for (mod in full) {
            for (ch in mod.chapters) {
                val md = readBookMarkdown(ch.file)
                for (match in re.findAll(md)) {
                    val rawPath = match.groupValues[1].replace(Regex("^(\\.\\./)+"), "").trim()
                    if (rawPath.isNotBlank()) paths.add(rawPath)
                }
            }
        }
        paths.toList()
    }

    private fun readAssetText(path: String): String {
        return context.assets.open(path).bufferedReader().use { it.readText() }
    }

    private fun parseLessonMeta(obj: JSONObject): LessonMeta {
        val taskObj = obj.getJSONObject("task")
        val task = LessonTask(
            goal = taskObj.getString("goal"),
            why = taskObj.getString("why"),
            estMinutes = taskObj.getInt("estMinutes"),
            steps = taskObj.getJSONArray("steps").toStringList(),
            checklist = taskObj.getJSONArray("checklist").toStringList(),
        )
        val chObj = obj.optJSONObject("challenge")
        val challenge = chObj?.let {
            LessonChallenge(
                title = it.getString("title"),
                prompt = it.getString("prompt"),
                starter = it.getString("starter"),
                harness = it.getString("harness"),
                expected = it.getString("expected"),
                hint = it.optNullableString("hint"),
            )
        }
        return LessonMeta(
            concepts = obj.getJSONArray("concepts").toStringList(),
            task = task,
            challenge = challenge,
        )
    }
}

private fun JSONArray.toStringList(): List<String> = buildList(length()) {
    for (i in 0 until length()) add(getString(i))
}

private fun JSONArray.toIntList(): List<Int> = buildList(length()) {
    for (i in 0 until length()) add(getInt(i))
}

private fun JSONObject.optNullableString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() && it != "null" }
}
