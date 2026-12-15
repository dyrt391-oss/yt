package com.yt.App.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.floor

data class EthiopianDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthNameAmharic: String,
    val monthNameEnglish: String,
    val formattedNumeric: String,
    val isLeapYear: Boolean
)

data class ZodiacSignInfo(
    val id: String,
    val symbol: String,
    val amharicName: String,
    val englishName: String,
    val dateRangeLabel: String,
    val element: String,
    val traits: String,
    val careerMatches: List<String>,
    val reflectionGuide: String,
    val dailyOutlook: String,
    val monthlyOutlook: String,
    val outlook2027: String
)

object EthiopianCalendarUtil {
    private const val JD_EPOCH_OFFSET_ETHIOPIC = 1723856

    val ETHIOPIAN_MONTHS = listOf(
        "መስከረም" to "Meskerem",
        "ጥቅምት" to "Tikimt",
        "ኅዳር" to "Hidar",
        "ታኅሣሥ" to "Tahsas",
        "ጥር" to "Tir",
        "የካቲት" to "Yekatit",
        "መጋቢት" to "Megabit",
        "ሚያዝያ" to "Miazia",
        "ግንቦት" to "Ginbot",
        "ሰኔ" to "Sene",
        "ሐምሌ" to "Hamle",
        "ነሐሴ" to "Nehase",
        "ጳጉሜን" to "Pagume"
    )

    val WEEKDAYS_AMHARIC = listOf(
        "እሑድ", "ሰኞ", "ማክሰኞ", "ረቡዕ", "ሐሙስ", "ዓርብ", "ቅዳሜ"
    )

    fun isEthiopianLeapYear(ethYear: Int): Boolean = ((ethYear + 1) % 4) == 0

    fun getEthiopianMonthDays(ethYear: Int, ethMonth: Int): Int {
        return when {
            ethMonth in 1..12 -> 30
            ethMonth == 13 -> if (isEthiopianLeapYear(ethYear)) 6 else 5
            else -> 30
        }
    }

    private fun gregorianToJdn(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun jdnToGregorian(jdn: Int): Triple<Int, Int, Int> {
        val a = jdn + 32044
        val b = (4 * a + 3) / 146097
        val c = a - (146097 * b) / 4
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = 100 * b + d - 4800 + (m / 10)
        return Triple(year, month, day)
    }

    private fun jdnToEthiopian(jdn: Int): EthiopianDate {
        val r = ((jdn - JD_EPOCH_OFFSET_ETHIOPIC) % 1461 + 1461) % 1461
        val n = (r % 365) + 365 * (r / 1460)
        val year = 4 * floor((jdn - JD_EPOCH_OFFSET_ETHIOPIC) / 1461.0).toInt() + (r / 365) - (r / 1460)
        val month = (n / 30) + 1
        val day = (n % 30) + 1
        val (am, en) = ETHIOPIAN_MONTHS.getOrElse(month - 1) { "ጳጉሜን" to "Pagume" }
        val fmt = "%02d-%02d-%04d".format(Locale.US, day, month, year)
        return EthiopianDate(
            year = year,
            month = month,
            day = day,
            monthNameAmharic = am,
            monthNameEnglish = en,
            formattedNumeric = fmt,
            isLeapYear = isEthiopianLeapYear(year)
        )
    }

    fun ethiopianToJdn(ethYear: Int, ethMonth: Int, ethDay: Int): Int {
        return (JD_EPOCH_OFFSET_ETHIOPIC + 365) +
            365 * (ethYear - 1) +
            floor(ethYear / 4.0).toInt() +
            30 * ethMonth +
            ethDay - 31
    }

    fun gregorianToEthiopian(year: Int, month: Int, day: Int): EthiopianDate {
        return jdnToEthiopian(gregorianToJdn(year, month, day))
    }

    fun ethiopianToGregorianIso(ethYear: Int, ethMonth: Int, ethDay: Int): String {
        val maxDays = getEthiopianMonthDays(ethYear, ethMonth)
        val clampedDay = ethDay.coerceIn(1, maxDays)
        val (gy, gm, gd) = jdnToGregorian(ethiopianToJdn(ethYear, ethMonth, clampedDay))
        return "%04d-%02d-%02d".format(Locale.US, gy, gm, gd)
    }

    fun isoToEthiopian(isoDate: String): EthiopianDate {
        val parts = isoDate.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                return gregorianToEthiopian(y, m, d)
            }
        }
        return todayEthiopian()
    }

    fun formatShortAmharicFromIso(isoDate: String): String {
        val eth = isoToEthiopian(isoDate)
        return "${eth.day} ${eth.monthNameAmharic} ${eth.year}"
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            Locale.US,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun todayEthiopian(): EthiopianDate {
        val cal = Calendar.getInstance()
        return gregorianToEthiopian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatClock12h(date: Date = Date()): String {
        val sdf = SimpleDateFormat("hh:mm:ss a", Locale.US)
        val cal = Calendar.getInstance().apply { time = date }
        val amDay = WEEKDAYS_AMHARIC.getOrElse(cal.get(Calendar.DAY_OF_WEEK) - 1) { "" }
        return "${sdf.format(date)} · $amDay"
    }

    val ZODIAC_SIGNS = listOf(
        ZodiacSignInfo(
            "aries", "♈", "መስቀል / በግ (Aries)", "Aries", "Mar 21 – Apr 19", "Fire",
            "Bold, action-oriented, pioneering leadership, direct communication.",
            listOf("Project Lead", "Entrepreneur", "Civil / Survey Engineer", "Operations Manager"),
            "Pause before big commitments; channel rapid energy into one flagship priority per week.",
            "High initiative energy favors starting tough surveys or clearing backlog items.",
            "Steady momentum if you balance speed with budget checkpoints.",
            "2027 Career & Finance: Leadership expansion arrives mid-year when documented skill meets reliability."
        ),
        ZodiacSignInfo(
            "taurus", "♉", "በሬ (Taurus)", "Taurus", "Apr 20 – May 20", "Earth",
            "Grounded, patient builder, strong material stewardship, calm persistence.",
            listOf("Real Estate & Land Planner", "Quantity Surveyor", "Finance & Treasury", "Culinary Craft"),
            "Automate monthly savings early and avoid holding onto rigid routines that slow growth.",
            "Practical focus pays off on spreadsheets, cost estimates, and home organization.",
            "Financial stability strengthens as slow, repeatable habits compound.",
            "2027 Career & Finance: Property, physical asset value, and long-horizon savings enter a reward phase."
        ),
        ZodiacSignInfo(
            "gemini", "♊", "መንታ (Gemini)", "Gemini", "May 21 – Jun 20", "Air",
            "Quick learner, versatile communicator, curious synthesizer of ideas.",
            listOf("Content Producer / Video", "Systems Analyst", "Technical Documentation", "Coordinator"),
            "Limit parallel tabs and finish two core deliverables before switching topics.",
            "Strong day for phone calls, forms, drafts, and learning new workflows.",
            "Communication opens collaborative doors across work and family projects.",
            "2027 Career & Finance: Multi-channel skills and media storytelling amplify your income reach."
        ),
        ZodiacSignInfo(
            "cancer", "♋", "ሸርጣን (Cancer)", "Cancer", "Jun 21 – Jul 22", "Water",
            "Protective, intuitive, deeply attentive to home, family, and emotional safety.",
            listOf("Architectural Interior Care", "Hospitality & Culinary", "Family Enterprise", "Advisory"),
            "Protect recharge hours and set clear boundaries around household vs work time.",
            "Warm intuition helps smooth family planning, meal prep, and savings goals.",
            "Domestic harmony reinforces calm focus on long-term security.",
            "2027 Career & Finance: Home-anchored investments and trusted partnerships bring steady resilience."
        ),
        ZodiacSignInfo(
            "leo", "♌", "አንበሳ (Leo)", "Leo", "Jul 23 – Aug 22", "Fire",
            "Confident, generous creator, warm executive presence and artistic pride.",
            listOf("Design Director", "Creative Studio Lead", "Public Presenter", "Founder"),
            "Lead with substance over applause and mentor someone quietly this week.",
            "Creative visibility peaks — ideal for presenting blueprints or recording scripts.",
            "Recognition grows naturally as consistent craft backs your confidence.",
            "2027 Career & Finance: Creative ownership and visible flagship projects attract senior backing."
        ),
        ZodiacSignInfo(
            "virgo", "♍", "ድንግል (Virgo)", "Virgo", "Aug 23 – Sep 22", "Earth",
            "Analytical, precision-driven, methodical problem solver with high craft standards.",
            listOf("CAD Drafter", "Quality Assurance", "Accounting & Audit", "Data Architecture"),
            "Progress beats perfection: ship clean drafts on schedule rather than over-polishing endlessly.",
            "Detail precision shines on measurements, estimates, and daily checklists.",
            "Refining daily habits frees unexpected hours and trims waste.",
            "2027 Career & Finance: Technical accuracy and organized workflows earn premium client trust."
        ),
        ZodiacSignInfo(
            "libra", "♎", "ሚዛን (Libra)", "Libra", "Sep 23 – Oct 22", "Air",
            "Diplomatic, aesthetic eye, fairness-minded mediator, balanced judgment.",
            listOf("Urban Design Liaison", "Client Relations", "Legal / Land Admin", "Art & Space Styling"),
            "Make clear yes/no decisions quickly instead of postponing to keep everyone happy.",
            "Balanced diplomacy resolves bottlenecks in team tasks and family logistics.",
            "Harmony between expenditure and savings stabilizes.",
            "2027 Career & Finance: Strategic partnerships and fair contracts unlock shared prosperity."
        ),
        ZodiacSignInfo(
            "scorpio", "♏", "ጊንጥ (Scorpio)", "Scorpio", "Oct 23 – Nov 21", "Water",
            "Deep researcher, tenacious strategist, fiercely committed once decided.",
            listOf("Structural Research", "Risk & Security", "Financial Strategy", "Investigative Audit"),
            "Channel intensity into rebuilding systems constructively rather than guarding old grudges.",
            "Deep focus cracks complex calculations and multi-step planning effortlessly.",
            "Quiet discipline yields measurable financial progress.",
            "2027 Career & Finance: Disciplined long-game positioning brings breakthrough autonomy."
        ),
        ZodiacSignInfo(
            "sagittarius", "♐", "ቀስተኛ (Sagittarius)", "Sagittarius", "Nov 22 – Dec 21", "Fire",
            "Optimistic visionary, big-picture thinker, loves exploration and freedom.",
            listOf("Regional Development", "Education & Training", "Media Storyteller", "Field Survey Lead"),
            "Pair bold horizons with daily calendar structure and expense tracking.",
            "Fresh perspective sparks useful ideas for upcoming travel or channel plans.",
            "Expansion thrives when grounded in weekly accountability.",
            "2027 Career & Finance: Cross-regional opportunities and teaching multiply your impact."
        ),
        ZodiacSignInfo(
            "capricorn", "♑", "ፍየል (Capricorn)", "Capricorn", "Dec 22 – Jan 19", "Earth",
            "Disciplined strategist, long-horizon builder, calm under heavy responsibility.",
            listOf("Lead Architect / Surveyor", "Construction Manager", "Portfolio Controller", "Executive"),
            "Schedule real rest and joy deliberately rather than treating fatigue as a badge of honor.",
            "Structured execution turns large multi-month goals into checked milestones.",
            "Steady authority and fiscal discipline pay visible dividends.",
            "2027 Career & Finance: Major structural milestones solidify multi-year financial independence."
        ),
        ZodiacSignInfo(
            "aquarius", "♒", "ውሃ ቀጂ (Aquarius)", "Aquarius", "Jan 20 – Feb 18", "Air",
            "Original systems thinker, future-oriented innovator, independent spirit.",
            listOf("Software & CAD Systems", "Urban Sustainability", "Product Architect", "Research"),
            "Translate visionary concepts into tangible step-by-step checklists people can follow.",
            "Inventive thinking uncovers smarter shortcuts in workflow automation.",
            "Forward-looking plans align smoothly with community support.",
            "2027 Career & Finance: Modern digital tooling and original methods differentiate your work."
        ),
        ZodiacSignInfo(
            "pisces", "♓", "ዓሣ (Pisces)", "Pisces", "Feb 19 – Mar 20", "Water",
            "Empathetic, imaginative, holistic pattern-senser with deep creative warmth.",
            listOf("Concept Architect", "Music & Film Editing", "Culinary Storytelling", "Wellness Coaching"),
            "Pair compassionate intuition with written budgets and clear calendar reminders.",
            "Creative inspiration flows strongly for home design, cooking, and reflection.",
            "Calm inner clarity guides wise financial and relational choices.",
            "2027 Career & Finance: Creative synthesis and trusted reputation bring serene abundance."
        )
    )

    fun detectZodiacFromGregorianIso(iso: String): ZodiacSignInfo? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val id = when {
            (m == 3 && d >= 21) || (m == 4 && d <= 19) -> "aries"
            (m == 4 && d >= 20) || (m == 5 && d <= 20) -> "taurus"
            (m == 5 && d >= 21) || (m == 6 && d <= 20) -> "gemini"
            (m == 6 && d >= 21) || (m == 7 && d <= 22) -> "cancer"
            (m == 7 && d >= 23) || (m == 8 && d <= 22) -> "leo"
            (m == 8 && d >= 23) || (m == 9 && d <= 22) -> "virgo"
            (m == 9 && d >= 23) || (m == 10 && d <= 22) -> "libra"
            (m == 10 && d >= 23) || (m == 11 && d <= 21) -> "scorpio"
            (m == 11 && d >= 22) || (m == 12 && d <= 21) -> "sagittarius"
            (m == 12 && d >= 22) || (m == 1 && d <= 19) -> "capricorn"
            (m == 1 && d >= 20) || (m == 2 && d <= 18) -> "aquarius"
            else -> "pisces"
        }
        return ZODIAC_SIGNS.firstOrNull { it.id == id }
    }
}
