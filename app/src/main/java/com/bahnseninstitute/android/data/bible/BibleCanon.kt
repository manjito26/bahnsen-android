package com.bahnseninstitute.android.data.bible

data class BibleBook(
    val name: String,
    val aliases: List<String>,
    val versesPerChapter: List<Int>,
) {
    val chapterCount: Int get() = versesPerChapter.size
    fun verseCount(chapter: Int): Int = versesPerChapter.getOrNull((chapter - 1).coerceAtLeast(0)) ?: 1
}

object BibleCanon {
    val books: List<BibleBook> = listOf(
        BibleBook("Genesis", listOf("Gen", "Ge", "Gn"), listOf(31, 25, 24, 26, 32, 22, 24, 22, 29, 32, 32, 20, 18, 24, 21, 16, 27, 33, 38, 18, 34, 24, 20, 67, 34, 35, 46, 22, 35, 43, 55, 32, 20, 31, 29, 43, 36, 30, 23, 23, 57, 38, 34, 34, 28, 34, 31, 22, 33, 26)),
        BibleBook("Exodus", listOf("Exod", "Exo", "Ex"), listOf(22, 25, 22, 31, 23, 30, 25, 32, 35, 29, 10, 51, 22, 31, 27, 36, 16, 27, 25, 26, 36, 31, 33, 18, 40, 37, 21, 43, 46, 38, 18, 35, 23, 35, 35, 38, 29, 31, 43, 38)),
        BibleBook("Leviticus", listOf("Lev", "Le", "Lv"), listOf(17, 16, 17, 35, 19, 30, 38, 36, 24, 20, 47, 8, 59, 57, 33, 34, 16, 30, 37, 27, 24, 33, 44, 23, 55, 46, 34)),
        BibleBook("Numbers", listOf("Num", "Nu", "Nm", "Nb"), listOf(54, 34, 51, 49, 31, 27, 89, 26, 23, 36, 35, 16, 33, 45, 41, 50, 13, 32, 22, 29, 35, 41, 30, 25, 18, 65, 23, 31, 40, 16, 54, 42, 56, 29, 34, 13)),
        BibleBook("Deuteronomy", listOf("Deut", "Deu", "Dt"), listOf(46, 37, 29, 49, 33, 25, 26, 20, 29, 22, 32, 32, 18, 29, 23, 22, 20, 22, 21, 20, 23, 30, 25, 22, 19, 19, 26, 68, 29, 20, 30, 52, 29, 12)),
        BibleBook("Joshua", listOf("Josh", "Jos", "Jsh"), listOf(18, 24, 17, 24, 15, 27, 26, 35, 27, 43, 23, 24, 33, 15, 63, 10, 18, 28, 51, 9, 45, 34, 16, 33)),
        BibleBook("Judges", listOf("Judg", "Jdg", "Jg", "Jdgs"), listOf(36, 23, 31, 24, 31, 40, 25, 35, 57, 18, 40, 15, 25, 20, 20, 31, 13, 31, 30, 48, 25)),
        BibleBook("Ruth", listOf("Ru", "Rth"), listOf(22, 23, 18, 22)),
        BibleBook("1 Samuel", listOf("1 Sam", "1Sam", "1 Sa", "1Sa", "1 Sm", "1Sm", "I Samuel", "I Sam"), listOf(28, 36, 21, 22, 12, 21, 17, 22, 27, 27, 15, 25, 23, 52, 35, 23, 58, 30, 24, 42, 15, 23, 29, 22, 44, 25, 12, 25, 11, 31, 13)),
        BibleBook("2 Samuel", listOf("2 Sam", "2Sam", "2 Sa", "2Sa", "2 Sm", "2Sm", "II Samuel", "II Sam"), listOf(27, 32, 39, 12, 25, 23, 29, 18, 13, 19, 27, 31, 39, 33, 37, 23, 29, 33, 43, 26, 22, 51, 39, 25)),
        BibleBook("1 Kings", listOf("1 Kgs", "1Kgs", "1 Ki", "1Ki", "1 Kings", "I Kings", "I Kgs"), listOf(53, 46, 28, 34, 18, 38, 51, 66, 28, 29, 43, 33, 34, 31, 34, 34, 24, 46, 21, 43, 29, 53)),
        BibleBook("2 Kings", listOf("2 Kgs", "2Kgs", "2 Ki", "2Ki", "2 Kings", "II Kings", "II Kgs"), listOf(18, 25, 27, 44, 27, 33, 20, 29, 37, 36, 21, 21, 25, 29, 38, 20, 41, 37, 37, 21, 26, 20, 37, 20, 30)),
        BibleBook("1 Chronicles", listOf("1 Chron", "1Chron", "1 Chr", "1Chr", "I Chronicles", "I Chron"), listOf(54, 55, 24, 43, 26, 81, 40, 40, 44, 14, 47, 40, 14, 17, 29, 43, 27, 17, 19, 8, 30, 19, 32, 31, 31, 32, 34, 21, 30)),
        BibleBook("2 Chronicles", listOf("2 Chron", "2Chron", "2 Chr", "2Chr", "II Chronicles", "II Chron"), listOf(17, 18, 17, 22, 14, 42, 22, 18, 31, 19, 23, 16, 22, 15, 19, 14, 19, 34, 11, 37, 20, 12, 21, 27, 28, 23, 9, 27, 36, 27, 21, 33, 25, 33, 27, 23)),
        BibleBook("Ezra", listOf("Ezr", "Ez"), listOf(11, 70, 13, 24, 17, 22, 28, 36, 15, 44)),
        BibleBook("Nehemiah", listOf("Neh", "Ne"), listOf(11, 20, 32, 23, 19, 19, 73, 18, 38, 39, 36, 47, 31)),
        BibleBook("Esther", listOf("Esth", "Est", "Es"), listOf(22, 23, 15, 17, 14, 14, 10, 17, 32, 3)),
        BibleBook("Job", listOf("Jb"), listOf(22, 13, 26, 21, 27, 30, 21, 22, 35, 22, 20, 25, 28, 22, 35, 22, 16, 21, 29, 29, 34, 30, 17, 25, 6, 14, 23, 28, 25, 31, 40, 22, 33, 37, 16, 33, 24, 41, 30, 24, 34, 17)),
        BibleBook("Psalms", listOf("Psalm", "Ps", "Psa", "Psm", "Pss"), listOf(6, 12, 8, 8, 12, 10, 17, 9, 20, 18, 7, 8, 6, 7, 5, 11, 15, 50, 14, 9, 13, 31, 6, 10, 22, 12, 14, 9, 11, 12, 24, 11, 22, 22, 28, 12, 40, 22, 13, 17, 13, 11, 5, 26, 17, 11, 9, 14, 20, 23, 19, 9, 6, 7, 23, 13, 11, 11, 17, 12, 8, 12, 11, 10, 13, 20, 7, 35, 36, 5, 24, 20, 28, 23, 10, 12, 20, 72, 13, 19, 16, 8, 18, 12, 13, 17, 7, 18, 52, 17, 16, 15, 5, 23, 11, 13, 12, 9, 9, 5, 8, 28, 22, 35, 45, 48, 43, 13, 31, 7, 10, 10, 9, 8, 18, 19, 2, 29, 176, 7, 8, 9, 4, 8, 5, 6, 5, 6, 8, 8, 3, 18, 3, 3, 21, 26, 9, 8, 24, 13, 10, 7, 12, 15, 21, 10, 20, 14, 9, 6)),
        BibleBook("Proverbs", listOf("Prov", "Pro", "Pr", "Prv"), listOf(33, 22, 35, 27, 23, 35, 27, 36, 18, 32, 31, 28, 25, 35, 33, 33, 28, 24, 29, 30, 31, 29, 35, 34, 28, 28, 27, 28, 27, 33, 31)),
        BibleBook("Ecclesiastes", listOf("Eccl", "Eccles", "Ecc", "Ec", "Qoh"), listOf(18, 26, 22, 16, 20, 12, 29, 17, 18, 20, 10, 14)),
        BibleBook("Song of Solomon", listOf("Song", "SOS", "So", "Canticle", "Canticles", "Song of Songs"), listOf(17, 17, 11, 16, 16, 13, 13, 14)),
        BibleBook("Isaiah", listOf("Isa", "Is"), listOf(31, 22, 26, 6, 30, 13, 25, 22, 21, 34, 16, 6, 22, 32, 9, 14, 14, 7, 25, 6, 17, 25, 18, 23, 12, 21, 13, 29, 24, 33, 9, 20, 24, 17, 10, 22, 38, 22, 8, 31, 29, 25, 28, 28, 25, 13, 15, 22, 26, 11, 23, 15, 12, 17, 13, 12, 21, 14, 21, 22, 11, 12, 19, 12, 25, 24)),
        BibleBook("Jeremiah", listOf("Jer", "Je", "Jr"), listOf(19, 37, 25, 31, 31, 30, 34, 22, 26, 25, 23, 17, 27, 22, 21, 21, 27, 23, 15, 18, 14, 30, 40, 10, 38, 24, 22, 17, 32, 24, 40, 44, 26, 22, 19, 32, 21, 28, 18, 16, 18, 22, 13, 30, 5, 28, 7, 47, 39, 46, 64, 34)),
        BibleBook("Lamentations", listOf("Lam", "La"), listOf(22, 22, 66, 22, 22)),
        BibleBook("Ezekiel", listOf("Ezek", "Eze", "Ezk"), listOf(28, 10, 27, 17, 17, 14, 27, 18, 11, 22, 25, 28, 23, 23, 8, 63, 24, 32, 14, 49, 32, 31, 49, 27, 17, 21, 36, 26, 21, 26, 18, 32, 33, 31, 15, 38, 28, 23, 29, 49, 26, 20, 27, 31, 25, 24, 23, 35)),
        BibleBook("Daniel", listOf("Dan", "Da", "Dn"), listOf(21, 49, 30, 37, 31, 28, 28, 27, 27, 21, 45, 13)),
        BibleBook("Hosea", listOf("Hos", "Ho"), listOf(11, 23, 5, 19, 15, 11, 16, 14, 17, 15, 12, 14, 16, 9)),
        BibleBook("Joel", listOf("Joe", "Jl"), listOf(20, 32, 21)),
        BibleBook("Amos", listOf("Am"), listOf(15, 16, 15, 13, 27, 14, 17, 14, 15)),
        BibleBook("Obadiah", listOf("Obad", "Ob"), listOf(21)),
        BibleBook("Jonah", listOf("Jnh", "Jon"), listOf(17, 10, 10, 11)),
        BibleBook("Micah", listOf("Mic", "Mc"), listOf(16, 13, 12, 13, 15, 16, 20)),
        BibleBook("Nahum", listOf("Nah", "Na"), listOf(15, 13, 19)),
        BibleBook("Habakkuk", listOf("Hab", "Hb"), listOf(17, 20, 19)),
        BibleBook("Zephaniah", listOf("Zeph", "Zep", "Zp"), listOf(18, 15, 20)),
        BibleBook("Haggai", listOf("Hag", "Hg"), listOf(15, 23)),
        BibleBook("Zechariah", listOf("Zech", "Zec", "Zc"), listOf(21, 13, 10, 14, 11, 15, 14, 23, 17, 12, 17, 14, 9, 21)),
        BibleBook("Malachi", listOf("Mal", "Ml"), listOf(14, 17, 18, 6)),
        BibleBook("Matthew", listOf("Matt", "Mat", "Mt"), listOf(25, 23, 17, 25, 48, 34, 29, 34, 38, 42, 30, 50, 58, 36, 39, 28, 27, 35, 30, 34, 46, 46, 39, 51, 46, 75, 66, 20)),
        BibleBook("Mark", listOf("Mar", "Mk", "Mr"), listOf(45, 28, 35, 41, 43, 56, 37, 38, 50, 52, 33, 44, 37, 72, 47, 20)),
        BibleBook("Luke", listOf("Luk", "Lk"), listOf(80, 52, 38, 44, 39, 49, 50, 56, 62, 42, 54, 59, 35, 35, 32, 31, 37, 43, 48, 47, 38, 71, 56, 53)),
        BibleBook("John", listOf("Jhn", "Jn", "Joh"), listOf(51, 25, 36, 54, 47, 71, 53, 59, 41, 42, 57, 50, 38, 31, 27, 33, 26, 40, 42, 31, 25)),
        BibleBook("Acts", listOf("Act", "Ac"), listOf(26, 47, 26, 37, 42, 15, 60, 40, 43, 48, 30, 25, 52, 28, 41, 40, 34, 28, 41, 38, 40, 30, 35, 27, 27, 32, 44, 31)),
        BibleBook("Romans", listOf("Rom", "Ro", "Rm"), listOf(32, 29, 31, 25, 21, 23, 25, 39, 33, 21, 36, 21, 14, 23, 33, 27)),
        BibleBook("1 Corinthians", listOf("1 Cor", "1Cor", "1 Co", "1Co", "I Corinthians", "I Cor"), listOf(31, 16, 23, 21, 13, 20, 40, 13, 27, 33, 34, 31, 13, 40, 58, 24)),
        BibleBook("2 Corinthians", listOf("2 Cor", "2Cor", "2 Co", "2Co", "II Corinthians", "II Cor"), listOf(24, 17, 18, 18, 21, 18, 16, 24, 15, 18, 33, 21, 14)),
        BibleBook("Galatians", listOf("Gal", "Ga"), listOf(24, 21, 29, 31, 26, 18)),
        BibleBook("Ephesians", listOf("Eph", "Ephes"), listOf(23, 22, 21, 32, 33, 24)),
        BibleBook("Philippians", listOf("Phil", "Php", "Pp"), listOf(30, 30, 21, 23)),
        BibleBook("Colossians", listOf("Col", "Co"), listOf(29, 23, 25, 18)),
        BibleBook("1 Thessalonians", listOf("1 Thess", "1Thess", "1 Thes", "1Thes", "1 Th", "1Th", "I Thessalonians"), listOf(10, 20, 13, 18, 28)),
        BibleBook("2 Thessalonians", listOf("2 Thess", "2Thess", "2 Thes", "2Thes", "2 Th", "2Th", "II Thessalonians"), listOf(12, 17, 18)),
        BibleBook("1 Timothy", listOf("1 Tim", "1Tim", "1 Ti", "1Ti", "I Timothy", "I Tim"), listOf(20, 15, 16, 16, 25, 21)),
        BibleBook("2 Timothy", listOf("2 Tim", "2Tim", "2 Ti", "2Ti", "II Timothy", "II Tim"), listOf(18, 26, 17, 22)),
        BibleBook("Titus", listOf("Tit", "Ti"), listOf(16, 15, 15)),
        BibleBook("Philemon", listOf("Phlm", "Phm"), listOf(25)),
        BibleBook("Hebrews", listOf("Heb"), listOf(14, 18, 19, 16, 14, 20, 28, 13, 28, 39, 40, 29, 25)),
        BibleBook("James", listOf("Jas", "Jm"), listOf(27, 26, 18, 17, 20)),
        BibleBook("1 Peter", listOf("1 Pet", "1Pet", "1 Pe", "1Pe", "1 Pt", "1Pt", "I Peter", "I Pet"), listOf(25, 25, 22, 19, 14)),
        BibleBook("2 Peter", listOf("2 Pet", "2Pet", "2 Pe", "2Pe", "2 Pt", "2Pt", "II Peter", "II Pet"), listOf(21, 22, 18)),
        BibleBook("1 John", listOf("1 John", "1John", "1 Jn", "1Jn", "1 Jo", "I John"), listOf(10, 29, 24, 21, 21)),
        BibleBook("2 John", listOf("2 John", "2John", "2 Jn", "2Jn", "II John"), listOf(13)),
        BibleBook("3 John", listOf("3 John", "3John", "3 Jn", "3Jn", "III John"), listOf(14)),
        BibleBook("Jude", listOf("Jud", "Jd"), listOf(25)),
        BibleBook("Revelation", listOf("Rev", "Re", "Apocalypse"), listOf(20, 29, 22, 11, 14, 17, 17, 13, 21, 11, 19, 17, 18, 20, 8, 21, 18, 24, 21, 15, 27, 21)),
    )

    private val lookup: Map<String, BibleBook> = buildMap {
        books.forEach { book ->
            (listOf(book.name) + book.aliases).forEach { key ->
                put(normalize(key), book)
            }
        }
    }

    fun normalize(value: String): String =
        value.lowercase().replace(Regex("[\\s._-]"), "")

    fun find(name: String): BibleBook? = lookup[normalize(name)]

    fun default(): BibleBook = books.first()

    data class Ref(
        val book: String,
        val chapter: Int,
        val verse: Int? = null,
        val endVerse: Int? = null,
        val raw: String = "",
    )

    private val REF = Regex(
        """(?<book>[1-3]?\s*[A-Za-z][A-Za-z\s.']+)\s+(?<ch>\d+)(?:\s*:\s*(?<vs>\d+)(?:\s*[-–—]\s*(?<end>\d+))?)?""",
        RegexOption.IGNORE_CASE,
    )

    fun parseFirstRef(text: String): Ref? {
        val match = REF.find(text.trim()) ?: return null
        val book = find(match.groups["book"]?.value.orEmpty()) ?: return null
        val chapter = match.groups["ch"]?.value?.toIntOrNull() ?: return null
        if (chapter !in 1..book.chapterCount) return null
        val verse = match.groups["vs"]?.value?.toIntOrNull()
        val end = match.groups["end"]?.value?.toIntOrNull()
        return Ref(book.name, chapter, verse, end, match.value.trim())
    }
}

