package com.yt.App.zodiac

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

enum class ZodiacSubView(val id: String, val labelAm: String, val labelEn: String) {
    HOME("home", "መነሻ", "Hub"),
    PROFILE("profile", "የግል መገለጫ", "Profile"),
    SIGNS("signs", "12ቱ ኮከቦች", "12 Signs"),
    PERSONALITY("personality", "ባህሪ", "Personality"),
    LUCKY_NUMBERS("lucky_numbers", "የዕድል ቁጥሮች", "Lucky Numbers"),
    LUCKY_DAYS("lucky_days", "የዕድል ቀናት", "Lucky Days"),
    LUCKY_HOURS("lucky_hours", "የዕድል ሰዓታት", "Lucky Hours"),
    LUCKY_COLORS("lucky_colors", "ቀለሞች እና ድንጋይ", "Colors & Stone"),
    DAILY("daily", "የዕለት ሆሮስኮፕ", "Daily"),
    WEEKLY("weekly", "የሳምንት መመሪያ", "Weekly"),
    MONTHLY("monthly", "የወር መመሪያ", "Monthly"),
    LOVE("love", "ፍቅር", "Love"),
    COMPATIBILITY("compatibility", "ስምምነት (12×12)", "Compatibility"),
    CAREER("career", "ሥራ እና ትምህርት", "Career & Study"),
    MONEY("money", "ገንዘብ እና ቁጠባ", "Money & Savings"),
    HEALTH("health", "ጤና እና እረፍት", "Wellness"),
    TODO("todo", "መደረግ ያለባቸው", "To Do"),
    AVOID("avoid", "መጠንቀቅ ያለባቸው", "Avoid"),
    NOTIFICATIONS("notifications", "ማሳሰቢያዎች", "Reminders"),
    HISTORY("history", "ታሪክ", "History"),
    SETTINGS("settings", "ቅንብሮች", "Settings"),
    ABOUT("about", "ስለ ኮከብ", "About")
}

data class ZodiacSignDossier(
    val id: String,
    val symbol: String,
    val nameEn: String,
    val nameAm: String,
    val motifAm: String,
    val motifEn: String,
    val dateRangeEn: String,
    val dateRangeAm: String,
    val elementEn: String,
    val elementAm: String,
    val modalityEn: String,
    val modalityAm: String,
    val modernRulerEn: String,
    val traditionalRulerEn: String,
    val rulerNoteAm: String,
    val rulerNoteEn: String,
    val luckyDayEn: String,
    val luckyDayAm: String,
    val luckyNumbers: List<Int>,
    val colorsEn: List<String>,
    val colorsAm: List<String>,
    val colorHexes: List<Long>,
    val birthstoneEn: String,
    val birthstoneAm: String,
    val birthstoneMeaningAm: String,
    val birthstoneMeaningEn: String,
    val overviewAm: String,
    val overviewEn: String,
    val strengthsAm: List<String>,
    val strengthsEn: List<String>,
    val growthAreasAm: List<String>,
    val growthAreasEn: List<String>,
    val loveAm: String,
    val loveEn: String,
    val careersAm: List<String>,
    val careersEn: List<String>,
    val moneyAm: String,
    val moneyEn: String,
    val wellnessAm: String,
    val wellnessEn: String,
    val doItemsAm: List<String>,
    val doItemsEn: List<String>,
    val avoidItemsAm: List<String>,
    val avoidItemsEn: List<String>,
    val bestMatches: List<String>
)

data class EthiopianHourSlotSpec(
    val slotId: String,
    val hour24: Int,
    val etHourLabelAm: String,
    val etHourLabelEn: String,
    val gregLabel: String
)

data class EthiopianLuckyHourSlot(
    val slotId: String,
    val hour24: Int,
    val ethiopianLabelAm: String,
    val ethiopianLabelEn: String,
    val gregorianLabel: String,
    val purposeAm: String,
    val purposeEn: String,
    val score: Int,
    val actionAm: String,
    val actionEn: String
)

data class DailyHoroscope15(
    val dateIso: String,
    val signId: String,
    val energyScore: Int,
    val focusPct: Int,
    val overviewAm: String,
    val overviewEn: String,
    val loveAm: String,
    val loveEn: String,
    val workStudyAm: String,
    val workStudyEn: String,
    val moneyAm: String,
    val moneyEn: String,
    val emotionalAm: String,
    val emotionalEn: String,
    val decisionAm: String,
    val decisionEn: String,
    val luckyNumber: Int,
    val luckyColorAm: String,
    val luckyColorEn: String,
    val luckyColorHex: Long,
    val luckyHourSlot: EthiopianLuckyHourSlot,
    val relationshipToneAm: String,
    val relationshipToneEn: String,
    val todoAm: String,
    val todoEn: String,
    val avoidAm: String,
    val avoidEn: String,
    val eveningReflectionAm: String,
    val eveningReflectionEn: String,
    val affirmationAm: String,
    val affirmationEn: String
)

data class WeeklyGuideDay(
    val weekdayIndex: Int, // Calendar.SUNDAY=1 .. Calendar.SATURDAY=7
    val dayAm: String,
    val dayEn: String,
    val focusAm: String,
    val focusEn: String,
    val energy: Int,
    val isPowerDay: Boolean
)

data class MonthlyGuideDossier(
    val monthKey: String,
    val themeAm: String,
    val themeEn: String,
    val mainGoalAm: String,
    val mainGoalEn: String,
    val workActionAm: String,
    val workActionEn: String,
    val moneyActionAm: String,
    val moneyActionEn: String,
    val relationshipActionAm: String,
    val relationshipActionEn: String,
    val growthActionAm: String,
    val growthActionEn: String,
    val luckyNumbers: List<Int>,
    val colorsAm: List<String>,
    val colorsEn: List<String>,
    val reminderDays: List<Int>
)

data class LuckyNumbersReport(
    val dateIso: String,
    val primary: Int,
    val secondary: Int,
    val supporting: Int,
    val traditionalSet: List<Int>,
    val weekdayAm: String,
    val weekdayEn: String,
    val explanationAm: String,
    val explanationEn: String
)

data class LuckyDayEvaluation(
    val weekdayIndex: Int,
    val dayAm: String,
    val dayEn: String,
    val nextDateIso: String,
    val dateNumber: Int,
    val categoryAm: String,
    val categoryEn: String,
    val score: Int,
    val isTraditionalBest: Boolean,
    val recommendedNumber: Int,
    val colorAm: String,
    val colorEn: String,
    val colorHex: Long,
    val actionAm: String,
    val actionEn: String,
    val warningAm: String,
    val warningEn: String,
    val shortMessageAm: String,
    val shortMessageEn: String
)

data class ZodiacCompatibilityResult(
    val score: Int,
    val harmonyAm: String,
    val harmonyEn: String,
    val loveToneAm: String,
    val loveToneEn: String,
    val friendshipAm: String,
    val friendshipEn: String,
    val workAm: String,
    val workEn: String,
    val strengthsAm: String,
    val strengthsEn: String,
    val challengesAm: String,
    val challengesEn: String,
    val tipsAm: String,
    val tipsEn: String
)

data class CuspCheckResult(
    val isNearCusp: Boolean,
    val noteAm: String,
    val noteEn: String
)

data class ClampedEthiopianTime(
    val hour24: Int,
    val minute: Int,
    val postponedToTomorrow: Boolean
)

object ZodiacKnowledgeAndEngine {

    // Strictly daytime Ethiopian Time (Africa/Addis_Ababa) slots: 07:00 (ጠዋት 1:00) .. 21:00 (ማታ 3:00)
    val ETHIOPIAN_DAYTIME_SLOTS: List<EthiopianHourSlotSpec> = listOf(
        EthiopianHourSlotSpec("et_07", 7, "ጠዋት 1:00", "1:00 Morning (ET)", "07:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_09", 9, "ጠዋት 3:00", "3:00 Morning (ET)", "09:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_11", 11, "ረፋድ 5:00", "5:00 Late Morning (ET)", "11:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_13", 13, "ቀን 7:00", "7:00 Midday (ET)", "13:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_15", 15, "ከሰዓት 9:00", "9:00 Afternoon (ET)", "15:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_17", 17, "ከሰዓት 11:00", "11:00 Late Afternoon (ET)", "17:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_19", 19, "ምሽት 1:00", "1:00 Evening (ET)", "19:00 Africa/Addis_Ababa"),
        EthiopianHourSlotSpec("et_21", 21, "ማታ 3:00", "3:00 Night (ET)", "21:00 Africa/Addis_Ababa")
    )

    val ZODIAC_DOSSIERS: List<ZodiacSignDossier> = listOf(
        ZodiacSignDossier(
            id = "aries", symbol = "♈", nameEn = "Aries", nameAm = "ኤሪስ (በግ)",
            motifAm = "ቀዳሚ እሳታማ ተነሳሽነት", motifEn = "The Ram",
            dateRangeEn = "March 21 – April 19", dateRangeAm = "መጋቢት 12 – ሚያዝያ 11 (Mar 21 – Apr 19)",
            elementEn = "Fire", elementAm = "እሳት (Fire)", modalityEn = "Cardinal", modalityAm = "ተነሳሽ (Cardinal)",
            modernRulerEn = "Mars", traditionalRulerEn = "Mars",
            rulerNoteAm = "በዘመናዊም ሆነ በባህላዊ የኮከብ ስርዓቶች ገዢው ፕላኔት ማርስ ነው።",
            rulerNoteEn = "Ruled by Mars in both traditional and modern astrology.",
            luckyDayEn = "Tuesday", luckyDayAm = "ማክሰኞ", luckyNumbers = listOf(1, 9, 18),
            colorsEn = listOf("Crimson Red", "Amber Gold", "Pure White"),
            colorsAm = listOf("ቀይ", "ወርቃማ ቢጫ", "ነጭ"),
            colorHexes = listOf(0xFFDC2626, 0xFFF59E0B, 0xFFF8FAFC),
            birthstoneEn = "Diamond / Bloodstone", birthstoneAm = "አልማዝ / ብለድስቶን",
            birthstoneMeaningAm = "ግልጽ ድፍረትና በውሳኔ ጊዜ መቆምን የሚያመለክት ምሳሌ።",
            birthstoneMeaningEn = "Symbol of courage, clarity, and steady resolve.",
            overviewAm = "ኤሪስ በተፈጥሮው አዲስ ነገር ጀማሪ፣ ደፋር እና ፈጣን ውሳኔ ሰጪ ነው።",
            overviewEn = "Aries leads with bold initiative, direct energy, and pioneering drive.",
            strengthsAm = listOf("ፈጣን ተነሳሽነት", "ድፍረትና ግልጽነት", "የመሪነት አቅም", "ተስፋ አለመቁረጥ", "በችግር ጊዜ ቆራጥነት", "ቀጥተኛ ታማኝነት"),
            strengthsEn = listOf("Bold initiative", "Courageous clarity", "Natural leadership", "Resilient drive", "Decisive focus", "Honest directness"),
            growthAreasAm = listOf("ቸኩሎ ውሳኔ መስጠትን መቀነስ", "ትዕግሥትን ማዳበር", "የሌሎችን ፍጥነት ማክበር", "የተጀመረውን ማጠናቀቅ"),
            growthAreasEn = listOf("Slowing impulsive reactions", "Building steady patience", "Pacing teamwork", "Finishing started cycles"),
            loveAm = "በፍቅር ውስጥ ሐቀኛና ሞቅ ያለ አቀራረብ አለህ፤ ማዳመጥን ስትጨምር ግንኙነትህ ይጸናል።",
            loveEn = "Warm and honest in romance; patience and deep listening turn passion into lasting trust.",
            careersAm = listOf("የሥራ አመራር", "ኢንተርፕረነርሺፕ", "ምህንድስና እና ሜዳ ሥራ", "ስፖርት እና አሰልጣኝነት"),
            careersEn = listOf("Executive Leadership", "Entrepreneurship", "Field Engineering", "Athletic Coaching"),
            moneyAm = "ፈጣን ትርፍ ከመፈለግ ይልቅ የረጅም ጊዜ በጀት እና ቁጠባ ማዘጋጀት ውጤት ያመጣል።",
            moneyEn = "Channel quick energy into structured budgets before making bold purchases.",
            wellnessAm = "አካላዊ እንቅስቃሴና የውሃ አጠጣጥ ውጥረትን ለማርገብ ይረዳሉ።",
            wellnessEn = "Regular movement and steady hydration keep restless energy balanced.",
            doItemsAm = listOf("አንድ ዋና ግብ መርጠህ ጨርስ", "ለ10 ደቂቃ ጥልቅ ትንፋሽ ውሰድ", "ጠዋት ዕቅድህን ጻፍ"),
            doItemsEn = listOf("Complete one priority milestone", "Take 10 minutes of calm breathing", "Write morning priorities"),
            avoidItemsAm = listOf("በንዴት መልስ መስጠት", "ያልታቀደ ከፍተኛ ወጪ", "እረፍትን መርሳት"),
            avoidItemsEn = listOf("Reacting in heated moments", "Unplanned impulse spending", "Skipping proper sleep"),
            bestMatches = listOf("leo", "sagittarius", "gemini", "aquarius")
        ),
        ZodiacSignDossier(
            id = "taurus", symbol = "♉", nameEn = "Taurus", nameAm = "ቶረስ (በሬ)",
            motifAm = "የተረጋጋ መሬታዊ ጽናት", motifEn = "The Bull",
            dateRangeEn = "April 20 – May 20", dateRangeAm = "ሚያዝያ 12 – ግንቦት 12 (Apr 20 – May 20)",
            elementEn = "Earth", elementAm = "መሬት (Earth)", modalityEn = "Fixed", modalityAm = "ቋሚ (Fixed)",
            modernRulerEn = "Venus", traditionalRulerEn = "Venus",
            rulerNoteAm = "በሁለቱም የኮከብ ስርዓቶች ገዢው ፕላኔት ቪነስ ሲሆን ስነ-ውበትና ሚዛንን ያጎላል።",
            rulerNoteEn = "Ruled by Venus across traditional and modern traditions.",
            luckyDayEn = "Friday", luckyDayAm = "አርብ", luckyNumbers = listOf(2, 6, 15),
            colorsEn = listOf("Emerald Green", "Warm Cream", "Earthy Olive"),
            colorsAm = listOf("ኤመራልድ አረንጓዴ", "ክሬም", "ወይራ አረንጓዴ"),
            colorHexes = listOf(0xFF10B981, 0xFFF2E8D5, 0xFF65A30D),
            birthstoneEn = "Emerald", birthstoneAm = "ኤመራልድ",
            birthstoneMeaningAm = "የሰላም፣ የታማኝነት እና የጥንቃቄ እድገት ምልክት።",
            birthstoneMeaningEn = "Represents grounded growth, loyalty, and calm beauty.",
            overviewAm = "ቶረስ ታጋሽ፣ ታማኝ እና ተግባራዊ ነው። በተረጋጋ እርምጃ ዘላቂ ውጤት መገንባት ይወዳል።",
            overviewEn = "Taurus builds lasting security through patience, craftsmanship, and steady dedication.",
            strengthsAm = listOf("ጥልቅ ትዕግሥት", "ከፍተኛ ታማኝነት", "በተግባር የሚታይ ውጤት", "ጥሩ የውበት ስሜት", "የፋይናንስ ዲሲፕሊን", "ሰላማዊ መገኘት"),
            strengthsEn = listOf("Deep patience", "Unshakable loyalty", "Practical reliability", "Appreciation of quality", "Steady budgeting discipline", "Calming presence"),
            growthAreasAm = listOf("ለአዲስ ለውጥ ክፍት መሆን", "ግትርነትን ማለስለስ", "ፍጹምነትን በመጠበቅ አለመዘግየት"),
            growthAreasEn = listOf("Welcoming healthy change", "Softening stubborn stances", "Acting before waiting for perfection"),
            loveAm = "ታማኝነትና ቀጣይነት ያለው እንክብካቤ ለፍቅር ሕይወትህ ዋና ቁልፍ ናቸው።",
            loveEn = "Consistency, tenderness, and shared comfort strengthen your closest bonds.",
            careersAm = listOf("ፋይናንስ እና ባንክ", "አርክቴክቸር እና ዲዛይን", "ሪል እስቴት እና ግንባታ", "ምግብ እና መስተንግዶ"),
            careersEn = listOf("Banking & Finance", "Architecture & Design", "Construction & Real Estate", "Culinary Arts"),
            moneyAm = "በወርሃዊ ቁጠባ እና በጥራት ላይ የተመሰረተ ኢንቨስትመንት ተፈጥሯዊ ጥንካሬህ ነው።",
            moneyEn = "Consistent monthly savings and durable investments suit your nature.",
            wellnessAm = "የአንገትና የትከሻ ማሳሳብ፣ የእግር ጉዞ እና የተመጣጠነ ምግብ ይመከራል።",
            wellnessEn = "Gentle stretching, nature walks, and unhurried meals restore balance.",
            doItemsAm = listOf("ወጪና ገቢህን ፈትሽ", "የተረጋጋ የማታ እረፍት አድርግ", "ለአንድ አዲስ ሃሳብ እድል ስጥ"),
            doItemsEn = listOf("Review monthly savings allocations", "Enjoy calm evening rest", "Stay open to a helpful new method"),
            avoidItemsAm = listOf("ለውጥን ያለ ምክንያት መቃወም", "ስሜትን ሳይገልጹ መያዝ", "ከልክ ያለፈ መዘግየት"),
            avoidItemsEn = listOf("Resisting useful change", "Bottling quiet frustrations", "Overworking comfort routines"),
            bestMatches = listOf("virgo", "capricorn", "cancer", "pisces")
        ),
        ZodiacSignDossier(
            id = "gemini", symbol = "♊", nameEn = "Gemini", nameAm = "ጀሚኒ (መንታ)",
            motifAm = "ንቁ ሃሳብ እና ግንኙነት", motifEn = "The Twins",
            dateRangeEn = "May 21 – June 20", dateRangeAm = "ግንቦት 13 – ሰኔ 13 (May 21 – Jun 20)",
            elementEn = "Air", elementAm = "አየር (Air)", modalityEn = "Mutable", modalityAm = "ተለዋዋጭ (Mutable)",
            modernRulerEn = "Mercury", traditionalRulerEn = "Mercury",
            rulerNoteAm = "በመርኩሪ የሚመራ ሲሆን ንግግርን፣ መማርን እና ፈጣን መረዳትን ያጎላል።",
            rulerNoteEn = "Ruled by Mercury, highlighting communication, curiosity, and adaptability.",
            luckyDayEn = "Wednesday", luckyDayAm = "ረቡዕ", luckyNumbers = listOf(5, 14, 23),
            colorsEn = listOf("Sky Gold", "Bright Aqua", "Silver Slate"),
            colorsAm = listOf("ብሩህ ቢጫ", "ሰማያዊ", "ብር"),
            colorHexes = listOf(0xFFFACC15, 0xFF38BDF8, 0xFFCBD5E1),
            birthstoneEn = "Pearl / Agate", birthstoneAm = "ሉል / አጌት",
            birthstoneMeaningAm = "የተበታተነ ሃሳብን ወደ ግልጽ ትኩረት የመሰብሰብ ምልክት።",
            birthstoneMeaningEn = "Symbol of mental clarity and harmonious speech.",
            overviewAm = "ጀሚኒ ፈጣን ተማሪ፣ ብዙ ሃሳብ ያለው እና በንግግር ሰዎችን የሚያቀራርብ ነው።",
            overviewEn = "Gemini thrives on curiosity, witty dialogue, and bridging diverse ideas.",
            strengthsAm = listOf("ፈጣን የመማር ችሎታ", "ግልጽ የመግባባት ብቃት", "ተለዋዋጭ አስተሳሰብ", "ማህበራዊ ቅልጥፍና"),
            strengthsEn = listOf("Fast learning", "Clear communication", "Adaptable thinking", "Warm curiosity"),
            growthAreasAm = listOf("በአንድ ጊዜ ብዙ ነገር አለመጀመር", "ጥልቅ ትኩረትን መጠበቅ", "ወሬን ከተግባር ጋር ማጣመር"),
            growthAreasEn = listOf("Completing one project before starting three more", "Deep focus blocks", "Quiet listening"),
            loveAm = "ሃሳብን መጋራትና አብሮ መሳቅ ለግንኙነትህ ትልቅ ኃይል ይሰጣሉ።",
            loveEn = "Meaningful conversation and playful humor keep love vibrant.",
            careersAm = listOf("ሚዲያ እና ዩቲዩብ ፈጠራ", "ትምህርት እና ጋዜጠኝነት", "ሶፍትዌር እና ግብይት"),
            careersEn = listOf("YouTube & Digital Media", "Writing & Journalism", "Teaching & Marketing"),
            moneyAm = "ብዙ ትናንሽ ወጪዎችን በመመዝገብ የፋይናንስ ግልጽነትን መጠበቅ ያስፈልጋል።",
            moneyEn = "Track small recurring expenses carefully to keep cash flow steady.",
            wellnessAm = "ከስክሪን ርቆ ለ15 ደቂቃ ዝምታ መስጠት አእምሮን ያሳርፋል።",
            wellnessEn = "Screen breaks and light breathing quiet an overactive mind.",
            doItemsAm = listOf("ዋና 3 ተግባራትን ብቻ ጻፍ", "አንድ መጽሐፍ ወይም ትምህርት አንብብ", "ለወዳጅህ መልካም መልዕክት ላክ"),
            doItemsEn = listOf("Limit today to 3 key priorities", "Read or take structured notes", "Check in with a supportive friend"),
            avoidItemsAm = listOf("ትኩረትን በ10 ትሮች መበተን", "ያልተረጋገጠ መረጃ ማስተላለፍ"),
            avoidItemsEn = listOf("Splitting focus across ten tasks", "Making rushed promises"),
            bestMatches = listOf("libra", "aquarius", "aries", "leo")
        ),
        ZodiacSignDossier(
            id = "cancer", symbol = "♋", nameEn = "Cancer", nameAm = "ካንሰር (ሸርጣን)",
            motifAm = "የቤትና የልብ እንክብካቤ", motifEn = "The Crab",
            dateRangeEn = "June 21 – July 22", dateRangeAm = "ሰኔ 14 – ሐምሌ 15 (Jun 21 – Jul 22)",
            elementEn = "Water", elementAm = "ውሃ (Water)", modalityEn = "Cardinal", modalityAm = "ተነሳሽ (Cardinal)",
            modernRulerEn = "Moon", traditionalRulerEn = "Moon",
            rulerNoteAm = "በጨረቃ (Moon) የሚመራ ሲሆን ጥልቅ ስሜታዊ ግንዛቤና ቤተሰባዊ ጥበቃን ያሳያል።",
            rulerNoteEn = "Ruled by the Moon, deepening intuition, memory, and protective care.",
            luckyDayEn = "Monday", luckyDayAm = "ሰኞ", luckyNumbers = listOf(2, 7, 11),
            colorsEn = listOf("Moon Silver", "Sea Aqua", "Warm Ivory"),
            colorsAm = listOf("ብር", "ውሃማ አኳ", "ነጭ አይቮሪ"),
            colorHexes = listOf(0xFFE2E8F0, 0xFF2DD4BF, 0xFFF8FAFC),
            birthstoneEn = "Moonstone / Ruby", birthstoneAm = "ሙንስቶን / ሩቢ",
            birthstoneMeaningAm = "ስሜታዊ ሚዛንንና የቤት ሰላምን የሚያስታውስ ምልክት።",
            birthstoneMeaningEn = "Symbol of emotional balance, home warmth, and intuition.",
            overviewAm = "ካንሰር ሩህሩህ፣ ቤተሰብ ወዳድ እና ጥልቅ የውስጥ ስሜት ያለው ነው።",
            overviewEn = "Cancer nurtures loved ones with deep empathy, memory, and protective loyalty.",
            strengthsAm = listOf("ጥልቅ ርኅራኄ", "የቤተሰብ ታማኝነት", "ጠንካራ የውስጥ ስሜት", "ጥንቃቄ የተሞላበት አስተዳደር"),
            strengthsEn = listOf("Deep empathy", "Protective loyalty", "Strong intuition", "Careful stewardship"),
            growthAreasAm = listOf("ጤናማ ድንበር ማስቀመጥ", "ያለፈ ሃዘንን አለመሸከም", "ፍላጎትን በግልጽ መናገር"),
            growthAreasEn = listOf("Setting healthy emotional boundaries", "Letting go of old hurts", "Expressing needs clearly"),
            loveAm = "ደህንነትና እምነት ሲሰማህ ልብህን ሙሉ በሙሉ ትሰጣለህ።",
            loveEn = "Trust and gentle reassurance unlock deep devotion in relationships.",
            careersAm = listOf("ጤና እና እንክብካቤ", "ትምህርት", "የቤት ዲዛይን", "የምግብ ንግድ"),
            careersEn = listOf("Care & Counseling", "Education", "Hospitality & Culinary", "Home Design"),
            moneyAm = "የድንገተኛ ጊዜ መጠባበቂያ ቁጠባ ማዘጋጀት የአእምሮ ሰላም ይሰጥሃል።",
            moneyEn = "Building an emergency reserve creates peace of mind.",
            wellnessAm = "የሆድ ሰላም፣ በቂ ውሃ እና የቤት ውስጥ እረፍት ወሳኝ ናቸው።",
            wellnessEn = "Warm hydration and peaceful home downtime recharge your energy.",
            doItemsAm = listOf("ከቤተሰብ ጋር ጊዜ አሳልፍ", "ቤትህን ወይም ጠረጴዛህን አስተካክል", "ስሜትህን በማስታወሻ ጻፍ"),
            doItemsEn = listOf("Connect warmly with family", "Tidy your living workspace", "Journal quiet thoughts"),
            avoidItemsAm = listOf("የሌሎችን ስሜት ብቻ መሸከም", "በስሜት ተነሳስቶ ዝም ማለት"),
            avoidItemsEn = listOf("Absorbing everyone else’s stress", "Retreating silently without communicating"),
            bestMatches = listOf("scorpio", "pisces", "taurus", "virgo")
        ),
        ZodiacSignDossier(
            id = "leo", symbol = "♌", nameEn = "Leo", nameAm = "ሊዮ (አንበሳ)",
            motifAm = "ክብር፣ ፈጠራ እና ለጋስነት", motifEn = "The Lion",
            dateRangeEn = "July 23 – August 22", dateRangeAm = "ሐምሌ 16 – ነሐሴ 16 (Jul 23 – Aug 22)",
            elementEn = "Fire", elementAm = "እሳት (Fire)", modalityEn = "Fixed", modalityAm = "ቋሚ (Fixed)",
            modernRulerEn = "Sun", traditionalRulerEn = "Sun",
            rulerNoteAm = "በፀሐይ (Sun) የሚመራ ሲሆን ብሩህ መገኘትን፣ ፈጠራን እና የልብ ለጋስነትን ይወክላል።",
            rulerNoteEn = "Ruled by the Sun, radiating warmth, creativity, and confident leadership.",
            luckyDayEn = "Sunday", luckyDayAm = "እሁድ", luckyNumbers = listOf(1, 4, 10),
            colorsEn = listOf("Royal Gold", "Sunset Amber", "Deep Burgundy"),
            colorsAm = listOf("ወርቃማ", "ብርቱካናማ አምበር", "ቀይ"),
            colorHexes = listOf(0xFFD4AF37, 0xFFF97316, 0xFF991B1B),
            birthstoneEn = "Peridot / Ruby", birthstoneAm = "ፔሪዶት / ሩቢ",
            birthstoneMeaningAm = "የደስታ፣ የብርሃን እና የልበ ሙሉነት ምልክት።",
            birthstoneMeaningEn = "Represents dignity, joyful radiance, and generous spirit.",
            overviewAm = "ሊዮ ሞቅ ያለ ልብ፣ የፈጠራ ብቃት እና ሰዎችን የማነሳሳት ችሎታ አለው።",
            overviewEn = "Leo inspires others with generosity, creative pride, and warm presence.",
            strengthsAm = listOf("ለጋስ ልብ", "የፈጠራ ብሩህነት", "ታማኝ አመራር", "ተስፋ ሰጪ ጉልበት"),
            strengthsEn = listOf("Generous heart", "Creative charisma", "Loyal protection", "Uplifting warmth"),
            growthAreasAm = listOf("ትህትናን ማስቀደም", "ትችትን በሰላም መቀበል", "ለሌሎችም መድረክ መስጠት"),
            growthAreasEn = listOf("Welcoming constructive feedback", "Sharing the spotlight", "Checking pride gently"),
            loveAm = "አድናቆትን ስትሰጥና ስትቀበል ግንኙነትህ በፍቅር ይበራል።",
            loveEn = "Thoughtful appreciation and playful romance nourish your bond.",
            careersAm = listOf("ሚዲያ እና አቀራረብ", "አመራር", "ሥነ ጥበብ እና ዲዛይን", "ስልጠና"),
            careersEn = listOf("Media Presentation", "Creative Direction", "Leadership & Management", "Performing Arts"),
            moneyAm = "ለስጦታና ለውበት ከሚወጣ ወጪ በፊት የቁጠባ ድርሻን ማስቀደም ይጠቅማል።",
            moneyEn = "Automate monthly savings first before lifestyle and gift spending.",
            wellnessAm = "የልብ ጤና፣ የጧት ፀሐይ እና መደበኛ የጂም እንቅስቃሴ በጣም ይስማሙሃል።",
            wellnessEn = "Morning sunlight and steady cardio support heart vitality.",
            doItemsAm = listOf("አንድ የፈጠራ ሥራ አጠናቅቅ", "ለሰዎች በልብህ አመስግን", "ድፍረት የሚፈልግ እርምጃ ውሰድ"),
            doItemsEn = listOf("Share or finish a creative piece", "Praise someone sincerely", "Lead a task with calm grace"),
            avoidItemsAm = listOf("በክብር ስም መጨቃጨቅ", "ለውጫዊ እይታ ብቻ ወጪ ማድረግ"),
            avoidItemsEn = listOf("Turning minor feedback into pride battles", "Overspending for appearances"),
            bestMatches = listOf("aries", "sagittarius", "gemini", "libra")
        ),
        ZodiacSignDossier(
            id = "virgo", symbol = "♍", nameEn = "Virgo", nameAm = "ቪርጎ (ድንግል)",
            motifAm = "ዝርዝር ትክክለኛነት እና አገልግሎት", motifEn = "The Virgin",
            dateRangeEn = "August 23 – September 22", dateRangeAm = "ነሐሴ 17 – መስከረም 12 (Aug 23 – Sep 22)",
            elementEn = "Earth", elementAm = "መሬት (Earth)", modalityEn = "Mutable", modalityAm = "ተለዋዋጭ (Mutable)",
            modernRulerEn = "Mercury", traditionalRulerEn = "Mercury",
            rulerNoteAm = "በመርኩሪ የሚመራ ሲሆን ትንተናን፣ ስርዓትን እና ንጽህናን ያሳያል።",
            rulerNoteEn = "Ruled by Mercury, emphasizing clarity, precision, and practical service.",
            luckyDayEn = "Wednesday", luckyDayAm = "ረቡዕ", luckyNumbers = listOf(5, 14, 21),
            colorsEn = listOf("Forest Sage", "Navy Teal", "Soft Cream"),
            colorsAm = listOf("ሰላማዊ አረንጓዴ", "ጥቁር ሰማያዊ", "ክሬም"),
            colorHexes = listOf(0xFF4D7C0F, 0xFF0F766E, 0xFFF2E8D5),
            birthstoneEn = "Sapphire", birthstoneAm = "ሳፋየር",
            birthstoneMeaningAm = "የንጹህ ጥበብ፣ ትክክለኛነትና መረጋጋት ምልክት።",
            birthstoneMeaningEn = "Symbol of discernment, calm wisdom, and orderly focus.",
            overviewAm = "ቪርጎ በጥንቃቄ፣ በተደራጀ አሠራር እና ሰዎችን በተግባር በመርዳት ይታወቃል።",
            overviewEn = "Virgo brings quiet mastery, thoughtful organization, and caring reliability.",
            strengthsAm = listOf("ጥልቅ ትንተና", "የተደራጀ አሠራር", "ታማኝነት", "ችግር የመፍታት ችሎታ"),
            strengthsEn = listOf("Sharp analysis", "Dependable order", "Practical kindness", "Eye for quality"),
            growthAreasAm = listOf("ራስን ከመጠን በላይ አለመውቀስ", "ፍጹምነትን ከእድገት ጋር ማመጣጠን", "እረፍት መፍቀድ"),
            growthAreasEn = listOf("Reducing harsh self-criticism", "Accepting good-enough progress", "Allowing guilt-free rest"),
            loveAm = "ፍቅርን በትናንሽ አሳቢ ተግባራት ትገልጻለህ፤ በቃልም ማድነቅን ጨምር።",
            loveEn = "Actions show your devotion; pairing them with gentle spoken warmth deepens intimacy.",
            careersAm = listOf("ምህንድስና እና የመሬት ቅየሳ (Survey)", "ኦዲት እና ፋይናንስ", "ጤና እና ጥራት ቁጥጥር"),
            careersEn = listOf("Engineering & Land Survey", "Accounting & Audit", "Healthcare & Quality Assurance"),
            moneyAm = "በዝርዝር ሂሳብ መዝገብ እና በቁጠባ ዕቅድ ከሁሉም በላይ የተደራጀ ነህ።",
            moneyEn = "Detailed ledgers and disciplined tracking protect your long-term savings.",
            wellnessAm = "የምግብ ንጽህና፣ መደበኛ የእንቅልፍ ሰዓት እና የጭንቀት ቅነሳ ይጠቅሙሃል።",
            wellnessEn = "Clean nutrition, steady sleep hours, and calming evening routines protect wellness.",
            doItemsAm = listOf("የሥራ ዝርዝርህን አስተካክል", "አንድ ያለቀ ስራህን አድንቅ", "ንጹህ አየር ተንፍስ"),
            doItemsEn = listOf("Organize your top checklist", "Acknowledge progress made today", "Take a mindful walk"),
            avoidItemsAm = listOf("በጥቃቅን ስህተት መጨነቅ", "ሁሉንም ነገር ብቻህን ለማድረግ መሞከር"),
            avoidItemsEn = listOf("Overanalyzing tiny imperfections", "Refusing helpful support"),
            bestMatches = listOf("taurus", "capricorn", "cancer", "scorpio")
        ),
        ZodiacSignDossier(
            id = "libra", symbol = "♎", nameEn = "Libra", nameAm = "ሊብራ (ሚዛን)",
            motifAm = "ፍትህ፣ ውበት እና ስምምነት", motifEn = "The Scales",
            dateRangeEn = "September 23 – October 22", dateRangeAm = "መስከረም 13 – ጥቅምት 12 (Sep 23 – Oct 22)",
            elementEn = "Air", elementAm = "አየር (Air)", modalityEn = "Cardinal", modalityAm = "ተነሳሽ (Cardinal)",
            modernRulerEn = "Venus", traditionalRulerEn = "Venus",
            rulerNoteAm = "በቪነስ የሚመራ ሲሆን ፍትሃዊነትን፣ ስምምነትን እና ሚዛንን ያጎላል።",
            rulerNoteEn = "Ruled by Venus, championing balance, grace, and fairness.",
            luckyDayEn = "Friday", luckyDayAm = "አርብ", luckyNumbers = listOf(6, 15, 24),
            colorsEn = listOf("Rose Lavender", "Sky Blue", "Pearl Cream"),
            colorsAm = listOf("ላቬንደር", "ሰማያዊ", "ክሬም"),
            colorHexes = listOf(0xFFC084FC, 0xFF38BDF8, 0xFFF8FAFC),
            birthstoneEn = "Opal", birthstoneAm = "ኦፓል",
            birthstoneMeaningAm = "የሰላም፣ የፍትህ እና የግንኙነት ሚዛን ምልክት።",
            birthstoneMeaningEn = "Symbol of harmony, artistic grace, and fair judgment.",
            overviewAm = "ሊብራ ሰላም ወዳድ፣ ፍትሃዊ እና በግንኙነት ውስጥ ሚዛን ጠባቂ ነው።",
            overviewEn = "Libra seeks fairness, peaceful dialogue, and balanced beauty in daily life.",
            strengthsAm = listOf("ፍትሃዊ ፍርድ", "ዲፕሎማሲ እና አስታራቂነት", "የውበት ምርጫ", "ተግባቢ ባህሪ"),
            strengthsEn = listOf("Fair judgment", "Diplomatic tact", "Artistic eye", "Gracious partnership"),
            growthAreasAm = listOf("ውሳኔ አለማዘግየት", "ሰዎችን ለማስደሰት እውነትን አለመደበቅ", "የግል አቋም መያዝ"),
            growthAreasEn = listOf("Making timely decisions", "Saying no kindly", "Standing firm without pleasing everyone"),
            loveAm = "ግልጽና ሰላማዊ ውይይት የፍቅር ግንኙነትህን ያጠነክራል።",
            loveEn = "Mutual respect and open dialogue foster lasting harmony.",
            careersAm = listOf("ህግ እና ሽምግልና", "ዲዛይን እና ስነ ጥበብ", "የሰው ኃይል እና አማካሪነት"),
            careersEn = listOf("Law & Mediation", "Architecture & Styling", "Diplomacy & Advisory"),
            moneyAm = "ውሳኔ ከመውሰድህ በፊት ዋጋና ጥቅምን በንጽጽር ሰንጠረዥ መመልከት ይረዳል።",
            moneyEn = "Compare value and long-term cost carefully before big financial commitments.",
            wellnessAm = "የውሃ አጠጣጥ፣ የታችኛው ጀርባ እንቅስቃሴ እና ሰላማዊ ሙዚቃ ይመከራሉ።",
            wellnessEn = "Balanced hydration, gentle posture work, and peaceful rest restore equilibrium.",
            doItemsAm = listOf("አንድ የዘገየ ውሳኔ ዛሬ ወስን", "በክፍልህ ውስጥ ውበትና ንጽህና ፍጠር", "በአድልኦ ሳይሆን በሐቅ አዳምጥ"),
            doItemsEn = listOf("Finalize one pending decision today", "Refresh your workspace aesthetic", "Have an honest balanced talk"),
            avoidItemsAm = listOf("ውሳኔን ያለማቋረጥ ማስተላለፍ", "የራስህን ፍላጎት መርሳት"),
            avoidItemsEn = listOf("Endless fence-sitting", "Neglecting your own needs to keep peace"),
            bestMatches = listOf("gemini", "aquarius", "leo", "sagittarius")
        ),
        ZodiacSignDossier(
            id = "scorpio", symbol = "♏", nameEn = "Scorpio", nameAm = "ስኮርፒዮ (ጊንጥ)",
            motifAm = "ጥልቅ ትኩረት እና መታደስ", motifEn = "The Scorpion",
            dateRangeEn = "October 23 – November 21", dateRangeAm = "ጥቅምት 13 – ኅዳር 12 (Oct 23 – Nov 21)",
            elementEn = "Water", elementAm = "ውሃ (Water)", modalityEn = "Fixed", modalityAm = "ቋሚ (Fixed)",
            modernRulerEn = "Pluto", traditionalRulerEn = "Mars",
            rulerNoteAm = "በዘመናዊው አቆጣጠር ፕሉቶ፣ በባህላዊው ደግሞ ማርስ ገዢው ፕላኔቶች ናቸው።",
            rulerNoteEn = "Modern ruler Pluto; traditional ruler Mars — blending transformation with courage.",
            luckyDayEn = "Tuesday", luckyDayAm = "ማክሰኞ", luckyNumbers = listOf(4, 8, 13),
            colorsEn = listOf("Deep Plum", "Midnight Teal", "Obsidian Gold"),
            colorsAm = listOf("ጥቁር ወይን ጠጅ", "ጥልቅ አረንጓዴ ሰማያዊ", "ጥቁር እና ወርቃማ"),
            colorHexes = listOf(0xFF581C87, 0xFF115E59, 0xFFC8AA6E),
            birthstoneEn = "Topaz", birthstoneAm = "ቶፓዝ",
            birthstoneMeaningAm = "የጥልቅ ግንዛቤ፣ ታማኝነት እና ውስጣዊ ኃይል ምልክት።",
            birthstoneMeaningEn = "Symbol of inner depth, resilience, and clear truth.",
            overviewAm = "ስኮርፒዮ ጥልቅ አስተዋይ፣ ታማኝ እና አንድን ነገር እስከ መጨረሻው ድረስ የሚያጠና ነው።",
            overviewEn = "Scorpio brings penetrating focus, fearless honesty, and quiet loyalty.",
            strengthsAm = listOf("ጥልቅ ትኩረት", "ጠንካራ ታማኝነት", "ሚስጥር ጠባቂነት", "ችግርን ከስሩ መፍታት"),
            strengthsEn = listOf("Laser focus", "Fierce loyalty", "Emotional depth", "Transformative resilience"),
            growthAreasAm = listOf("ጥርጣሬን በመረጃ መተካት", "ይቅርታንና መልቀቅን መማር", "ከመጠን ያለፈ ቁጥጥርን መቀነስ"),
            growthAreasEn = listOf("Releasing rigid suspicion", "Practicing forgiveness", "Easing need for total control"),
            loveAm = "ግልጽነት እና እውነተኛ እምነት ሲኖሩ ጥልቅና የማይናወጥ ፍቅር ይፈጠራል።",
            loveEn = "Authenticity and deep trust unlock lifelong devotion.",
            careersAm = listOf("ምርምር እና ትንተና", "ደህንነት እና ቴክኖሎጂ", "ፋይናንስ እና ህክምና"),
            careersEn = listOf("Research & Investigation", "Cybersecurity & Tech", "Finance & Psychology"),
            moneyAm = "በረጅም ጊዜ ስትራቴጂ እና በጥበብ ቁጠባ ጠንካራ ሚስጥራዊ እድገት ታመጣለህ።",
            moneyEn = "Quiet long-term investing and debt discipline yield strong security.",
            wellnessAm = "ጥልቅ እንቅልፍ፣ ጸጥ ያለ የመዝናኛ ጊዜ እና ጭንቀትን መልቀቅ ወሳኝ ናቸው።",
            wellnessEn = "Restorative sleep and emotional release protect daily vitality.",
            doItemsAm = listOf("አንድ ውስብስብ ችግር በትኩረት ፍታ", "ታማኝነትን በተግባር አሳይ", "አላስፈላጊ ነገርን ጣል"),
            doItemsEn = listOf("Solve one complex priority deeply", "Let go of an old grudge", "Protect quiet focus time"),
            avoidItemsAm = listOf("ዝም ብሎ መጠራጠር", "በድብቅ ቁጣን ማከማቸት"),
            avoidItemsEn = listOf("Testing people silently", "Holding quiet resentment"),
            bestMatches = listOf("cancer", "pisces", "virgo", "capricorn")
        ),
        ZodiacSignDossier(
            id = "sagittarius", symbol = "♐", nameEn = "Sagittarius", nameAm = "ሳጂታሪየስ (ቀስተኛ)",
            motifAm = "እውቀት፣ ነጻነት እና ራዕይ", motifEn = "The Archer",
            dateRangeEn = "November 22 – December 21", dateRangeAm = "ኅዳር 13 – ታኅሣሥ 12 (Nov 22 – Dec 21)",
            elementEn = "Fire", elementAm = "እሳት (Fire)", modalityEn = "Mutable", modalityAm = "ተለዋዋጭ (Mutable)",
            modernRulerEn = "Jupiter", traditionalRulerEn = "Jupiter",
            rulerNoteAm = "በጁፒተር የሚመራ ሲሆን ሰፊ እይታን፣ ትምህርትን እና ተስፋን ያጎላል።",
            rulerNoteEn = "Ruled by Jupiter, expanding curiosity, optimism, and philosophical vision.",
            luckyDayEn = "Thursday", luckyDayAm = "ሐሙስ", luckyNumbers = listOf(3, 9, 21),
            colorsEn = listOf("Royal Purple", "Indigo", "Warm Gold"),
            colorsAm = listOf("ሐምራዊ", "ኢንዲጎ ሰማያዊ", "ወርቃማ"),
            colorHexes = listOf(0xFF7C3AED, 0xFF4F46E5, 0xFFF59E0B),
            birthstoneEn = "Turquoise", birthstoneAm = "ቱርኩይዝ",
            birthstoneMeaningAm = "የጉዞ ጥበቃ፣ የእውነት ፍለጋና የተስፋ ምልክት።",
            birthstoneMeaningEn = "Symbol of clear horizons, wisdom, and joyful adventure.",
            overviewAm = "ሳጂታሪየስ ተስፈኛ፣ እውቀት ፈላጊ እና ነጻነትን የሚወድ ነው።",
            overviewEn = "Sagittarius looks toward broad horizons with optimism, candor, and love of learning.",
            strengthsAm = listOf("ሰፊ ራዕይ", "ቀና ተስፋ", "የመማር ፍላጎት", "ሐቀኛ ንግግር"),
            strengthsEn = listOf("Expansive vision", "Warm optimism", "Love of learning", "Candid honesty"),
            growthAreasAm = listOf("ንግግርን በዘዴ ማቅረብ", "ዝርዝር ተግባራትን አለመርሳት", "ቃልን መጠበቅ"),
            growthAreasEn = listOf("Adding tact to honesty", "Tracking practical details", "Following through on routines"),
            loveAm = "ነጻነትንና የጋራ እድገትን የሚያከብር ግንኙነት ለልብህ ይስማማዋል።",
            loveEn = "Shared adventures, honesty, and space to grow keep love thriving.",
            careersAm = listOf("ትምህርት እና ስልጠና", "ጉዞ እና ዓለም አቀፍ ሥራ", "ጽሑፍ እና አማካሪነት"),
            careersEn = listOf("Education & Training", "Global Trade & Travel", "Publishing & Philosophy"),
            moneyAm = "ለአዳዲስ እቅዶች በጀት ገደብ ማበጀት ሃብትን ያስጠብቃል።",
            moneyEn = "Set concrete spending ceilings before launching new ventures.",
            wellnessAm = "ከቤት ውጪ እንቅስቃሴ፣ ሩጫ እና ትኩስ አየር ትልቅ ጉልበት ይሰጡሃል።",
            wellnessEn = "Outdoor movement and active legs keep your spirits bright.",
            doItemsAm = listOf("አዲስ ክህሎት ተማር", "የወደፊት ግብህን በግልጽ ጻፍ", "ከሰዎች ጋር ቀና ሃሳብ ተጋራ"),
            doItemsEn = listOf("Learn something inspiring today", "Sketch your 6-month vision", "Share encouraging perspective"),
            avoidItemsAm = listOf("ሳያስቡ ቃል መግባት", "የዛሬን ጥቃቅን ግዴታ መዝለል"),
            avoidItemsEn = listOf("Overpromising time", "Skipping essential small details"),
            bestMatches = listOf("aries", "leo", "libra", "aquarius")
        ),
        ZodiacSignDossier(
            id = "capricorn", symbol = "♑", nameEn = "Capricorn", nameAm = "ካፕሪኮርን (ፍየል)",
            motifAm = "ዲሲፕሊን እና ዘላቂ ከፍታ", motifEn = "The Sea-Goat",
            dateRangeEn = "December 22 – January 19", dateRangeAm = "ታኅሣሥ 13 – ጥር 11 (Dec 22 – Jan 19)",
            elementEn = "Earth", elementAm = "መሬት (Earth)", modalityEn = "Cardinal", modalityAm = "ተነሳሽ (Cardinal)",
            modernRulerEn = "Saturn", traditionalRulerEn = "Saturn",
            rulerNoteAm = "በሳተርን የሚመራ ሲሆን ትዕግሥትን፣ ኃላፊነትን እና መዋቅራዊ እድገትን ያሳያል።",
            rulerNoteEn = "Ruled by Saturn, honoring discipline, patience, and long-term mastery.",
            luckyDayEn = "Saturday", luckyDayAm = "ቅዳሜ", luckyNumbers = listOf(4, 8, 22),
            colorsEn = listOf("Charcoal Slate", "Forest Pine", "Antique Gold"),
            colorsAm = listOf("ጥቁር ግራጫ", "ጥልቅ አረንጓዴ", "ጥንታዊ ወርቅ"),
            colorHexes = listOf(0xFF334155, 0xFF065F46, 0xFFC8AA6E),
            birthstoneEn = "Garnet", birthstoneAm = "ጋርኔት",
            birthstoneMeaningAm = "የጽናት፣ የታማኝነት እና የጥረት ፍሬ ምልክት።",
            birthstoneMeaningEn = "Symbol of endurance, grounding, and steadfast purpose.",
            overviewAm = "ካፕሪኮርን ጠንካራ ሠራተኛ፣ አርቆ አሳቢ እና በዲሲፕሊን ትልቅ ግብ የሚመታ ነው።",
            overviewEn = "Capricorn climbs steadily toward durable achievements through patience and structure.",
            strengthsAm = listOf("ከፍተኛ ዲሲፕሊን", "ኃላፊነት መወጣት", "ስትራቴጂካዊ አስተሳሰብ", "ጽናት"),
            strengthsEn = listOf("Steady discipline", "Dependable leadership", "Strategic planning", "Long-term endurance"),
            growthAreasAm = listOf("ከሥራ በተጨማሪ ደስታን መፍቀድ", "ስሜትን ለቅርብ ሰዎች መክፈት", "ትንንሽ ድሎችን ማክበር"),
            growthAreasEn = listOf("Making time for rest and play", "Sharing softer feelings", "Celebrating small wins"),
            loveAm = "በተግባር የተደገፈ ታማኝነት ዋና መገለጫህ ነው፤ ጊዜ መስጠትን ጨምር።",
            loveEn = "Dependable loyalty anchors love; unhurried quality time softens routine.",
            careersAm = listOf("ኢንጂነሪንግ እና ግንባታ", "ከፍተኛ አመራር", "ፋይናንስ እና ህግ"),
            careersEn = listOf("Civil Engineering & Survey", "Executive Operations", "Finance & Governance"),
            moneyAm = "በረጅም ጊዜ ቁጠባና በንብረት ግንባታ በጣም ስኬታማ አካሄድ አለህ።",
            moneyEn = "Disciplined saving and durable asset building fit your nature.",
            wellnessAm = "የጉልበትና የጀርባ እንክብካቤ፣ እንዲሁም ከሥራ በኋላ እረፍት ያስፈልጋሉ።",
            wellnessEn = "Joint mobility, posture stretching, and firm work-stop boundaries support health.",
            doItemsAm = listOf("የረጅም ጊዜ ዕቅድህን አንድ ደረጃ አራምድ", "ለእረፍት 30 ደቂቃ አስቀምጥ", "ወዳጅህን በአድናቆት አበረታታ"),
            doItemsEn = listOf("Advance one long-term milestone", "Protect 30 minutes of guilt-free rest", "Encourage a teammate"),
            avoidItemsAm = listOf("እረፍትን እንደ ስንፍና መቁጠር", "በሁሉም ላይ ከባድ ጫና ማድረግ"),
            avoidItemsEn = listOf("Equating rest with laziness", "Carrying every duty alone"),
            bestMatches = listOf("taurus", "virgo", "scorpio", "pisces")
        ),
        ZodiacSignDossier(
            id = "aquarius", symbol = "♒", nameEn = "Aquarius", nameAm = "አኳሪየስ (ውሃ አፍሳሽ)",
            motifAm = "አዲስ ሃሳብ እና ሰብአዊነት", motifEn = "The Water Bearer",
            dateRangeEn = "January 20 – February 18", dateRangeAm = "ጥር 12 – የካቲት 11 (Jan 20 – Feb 18)",
            elementEn = "Air", elementAm = "አየር (Air)", modalityEn = "Fixed", modalityAm = "ቋሚ (Fixed)",
            modernRulerEn = "Uranus", traditionalRulerEn = "Saturn",
            rulerNoteAm = "በዘመናዊው አቆጣጠር ዩራነስ፣ በባህላዊው ደግሞ ሳተርን ገዢው ፕላኔቶች ናቸው።",
            rulerNoteEn = "Modern ruler Uranus; traditional ruler Saturn — uniting innovation with structure.",
            luckyDayEn = "Saturday", luckyDayAm = "ቅዳሜ", luckyNumbers = listOf(4, 7, 11),
            colorsEn = listOf("Electric Aqua", "Cobalt Blue", "Violet"),
            colorsAm = listOf("ብሩህ አኳ", "ኮባልት ሰማያዊ", "ቫዮሌት"),
            colorHexes = listOf(0xFF06B6D4, 0xFF2563EB, 0xFF8B5CF6),
            birthstoneEn = "Amethyst", birthstoneAm = "አሜቲስት",
            birthstoneMeaningAm = "የግልጽ አእምሮ፣ የሰላም እና የአዲስ ራዕይ ምልክት።",
            birthstoneMeaningEn = "Symbol of clear thought, originality, and calm insight.",
            overviewAm = "አኳሪየስ አዲስ አስተሳሰብ አምጪ፣ ነጻ አመለካከት ያለው እና ለማህበረሰብ የሚያስብ ነው።",
            overviewEn = "Aquarius champions original thinking, community progress, and independent vision.",
            strengthsAm = listOf("አዲስ ፈጠራ", "ሰብአዊ አመለካከት", "ነጻ አስተሳሰብ", "የወደፊት ትንበያ"),
            strengthsEn = listOf("Original thinking", "Humanitarian care", "Independent spirit", "Future-focused insight"),
            growthAreasAm = listOf("ከሃሳብ በተጨማሪ ከሰዎች ስሜት ጋር መገናኘት", "በተግባር ተከታታይነትን መጨመር"),
            growthAreasEn = listOf("Connecting emotionally alongside ideas", "Turning concepts into steady daily steps"),
            loveAm = "ጥልቅ ጓደኝነትና አእምሯዊ መግባባት ለፍቅር ሕይወትህ መሠረት ናቸው።",
            loveEn = "True friendship and mutual respect form the foundation of deep romance.",
            careersAm = listOf("ቴክኖሎጂ እና AI", "ማህበራዊ ልማት", "ምርምር እና የወደፊት ፕሮጀክቶች"),
            careersEn = listOf("Software & Systems Design", "Social Impact Projects", "Science & Innovation"),
            moneyAm = "በቴክኖሎጂ ወይም በአዲስ ፕሮጀክት ላይ ከመዋዕለ ንዋይ በፊት ተግባራዊ በጀት ማረጋገጥ ይጠቅማል።",
            moneyEn = "Pair visionary ideas with practical budget checkpoints.",
            wellnessAm = "የደም ዝውውር እንቅስቃሴ፣ ንጹህ ውሃ እና ከዲጂታል ጫጫታ እረፍት መውሰድ ይመከራሉ።",
            wellnessEn = "Circulation movement and periodic digital detox restore calm clarity.",
            doItemsAm = listOf("አዲስ መፍትሄ ጻፍ", "ከጓደኛ ወይም ቡድን ጋር ሃሳብ ተለዋወጥ", "ለ1 ሰዓት ስልክ አስቀምጥ"),
            doItemsEn = listOf("Sketch a fresh idea", "Collaborate with positive peers", "Take an offline recharge break"),
            avoidItemsAm = listOf("በስሜት መራቅ", "የሌሎችን ልማድ በግትርነት መንቀፍ"),
            avoidItemsEn = listOf("Detaching emotionally during closeness", "Being contrarian without listening"),
            bestMatches = listOf("gemini", "libra", "sagittarius", "aries")
        ),
        ZodiacSignDossier(
            id = "pisces", symbol = "♓", nameEn = "Pisces", nameAm = "ፒሰስ (ሁለት ዓሣዎች)",
            motifAm = "ሁለት ዓሣዎች በሰላማዊ ሞገድ (Two Fishes)", motifEn = "Two Fishes Swimming in Harmony",
            dateRangeEn = "February 19 – March 20", dateRangeAm = "የካቲት 12 – መጋቢት 11 (Feb 19 – Mar 20)",
            elementEn = "Water", elementAm = "ውሃ (Water)", modalityEn = "Mutable", modalityAm = "ተለዋዋጭ (Mutable)",
            modernRulerEn = "Neptune", traditionalRulerEn = "Jupiter",
            rulerNoteAm = "በዘመናዊው የኮከብ ስርዓት ገዢው ፕላኔት ኔፕቲዩን (Neptune) ሲሆን በባህላዊው ስርዓት ደግሞ ጁፒተር (Jupiter) ነው፤ ስለዚህ የፈጠራ ሃሳብና ጥበባዊ እይታ ከተስፋና እድገት ጋር ይጣመራሉ።",
            rulerNoteEn = "Modern Astrology attributes Pisces to Neptune (intuition & creativity), while Traditional Astrology attributes it to Jupiter (wisdom, abundance, and Thursday).",
            luckyDayEn = "Thursday", luckyDayAm = "ሐሙስ (Thursday)", luckyNumbers = listOf(3, 7, 12),
            colorsEn = listOf("Sea Green", "Aqua", "Lavender", "Purple"),
            colorsAm = listOf("የባህር አረንጓዴ (Sea Green)", "አኳ (Aqua)", "ላቬንደር (Lavender)", "ሐምራዊ (Purple)"),
            colorHexes = listOf(0xFF10B981, 0xFF2DD4BF, 0xFFA78BFA, 0xFF6D28D9),
            birthstoneEn = "Aquamarine", birthstoneAm = "አኳማሪን (Aquamarine)",
            birthstoneMeaningAm = "የባህር ውሃ መረጋጋትን፣ ግልጽ አስተሳሰብን፣ የልብ ሰላምንና ውስጣዊ ድፍረትን የሚወክል የፒሰስ የትውልድ ድንጋይ ነው።",
            birthstoneMeaningEn = "Aquamarine symbolizes serene ocean clarity, emotional renewal, calm communication, and gentle courage.",
            overviewAm = "ፒሰስ የሁለት ዓሣዎች ምልክት ያለው የውሃ ኮከብ ሲሆን ጥልቅ ርኅራኄ፣ ኃይለኛ የፈጠራ ምናብ እና ስውር ነገሮችን ቀድሞ የመረዳት ችሎታ አለው። ነፍስያህ ሰላምንና ትርጉም ያለው ግንኙነትን ትፈልጋለች።",
            overviewEn = "Pisces (Two Fishes) is a deeply compassionate, imaginative, and intuitive Water sign bridging quiet inner wisdom with practical kindness.",
            strengthsAm = listOf(
                "1. ጥልቅ ርኅራኄ — የሌሎችን ስሜት ሳይነገሩ መረዳት እና በደግነት መደገፍ።",
                "2. ከፍተኛ የፈጠራ ምናብ — በጥበብ፣ ጽሑፍ፣ ዲዛይን እና ሙዚቃ አዳዲስ ውበት መፍጠር።",
                "3. ጠንካራ የውስጥ ስሜት (Intuition) — የተደበቀውን እውነትና አቅጣጫ ቀድሞ መገንዘብ።",
                "4. ይቅር ባይነትና ለስላሳ ልብ — ሰላምን በመምረጥ ቂምን መተው።",
                "5. ተለዋዋጭነት — ከተለያዩ ሰዎችና ሁኔታዎች ጋር በሰላም መጣጣም።",
                "6. የመንፈሳዊ ጥልቀት ፍለጋ — ከላይ ላዩን ሳይሆን የሕይወትን ጥልቅ ትርጉም መፈለግ።",
                "7. ታማኝ አዳማጭነት — ሰዎች በሚያወሩበት ጊዜ ልባዊ ትኩረትና መጽናኛ መስጠት።",
                "8. ራስ ወዳድ ያልሆነ እርዳታ — ለቤተሰብና ለጓደኞች በጸጥታ ትልቅ ውለታ መዋል።",
                "9. የጥበብና የቀለም ስሜት — ውበትን፣ ድምጽንና ቅርጽን በጥልቀት ማድነቅ።",
                "10. ተስፋ የማይቆርጥ የውስጥ እምነት — ከከባድ ወቅት በኋላ እንደ ሞገድ እንደገና መነሳት።"
            ),
            strengthsEn = listOf(
                "1. Deep Empathy — Sensing unspoken feelings and offering sincere warmth.",
                "2. Rich Imagination — Turning quiet inspiration into art, design, or storytelling.",
                "3. Clear Intuition — Reading atmosphere and timing before facts fully surface.",
                "4. Forgiving Grace — Choosing inner peace over lingering resentment.",
                "5. Gentle Adaptability — Flowing gracefully with changing plans and diverse people.",
                "6. Soulful Depth — Seeking real meaning and purpose beneath everyday noise.",
                "7. Devoted Listening — Giving loved ones a safe space to feel heard.",
                "8. Quiet Generosity — Helping others steadily without seeking loud credit.",
                "9. Artistic Sensitivity — Fine appreciation for harmony, color, rhythm, and beauty.",
                "10. Resilient Faith — Rising softly after setbacks with renewed hope."
            ),
            growthAreasAm = listOf(
                "1. ጤናማ ድንበር ማስቀመጥ — “አይ” ማለት ሲገባ ፈርቶ ለሁሉም እሺ አለማለት።",
                "2. ከመጠን ያለፈ ህልምን ወደ ተግባር መቀየር — ሃሳብን በትናንሽ ዕለታዊ እርምጃዎች መጀመር።",
                "3. የሌሎችን ችግር ሁሉ አለመሸከም — እርዳታና የራስን የአእምሮ ሰላም መለየት።",
                "4. ግልጽ የፋይናንስ ክትትል — ገንዘብን በስሜት ወይም በቸልታ ሳይሆን በዕቅድ መያዝ።",
                "5. ከጭንቀት መሸሽን መቀነስ — ከባድ ውሳኔዎችን በማዘግየት ፈንታ ፊት ለፊት መፍታት።",
                "6. የጊዜ ሰሌዳ ማክበር — ሰዓትንና ቀጠሮዎችን በማስታወሻ በመያዝ ተከታታይነት ማሳደግ።",
                "7. ስሜታዊ መዋዠቅን ማረጋጋት — ስሜት ሲከብድ በእንቅስቃሴና በውሃ መዝናናት።",
                "8. ራስን ማስቀደምን መለማመድ — ለራስ ፍላጎትና እረፍት ያለ ጥፋተኝነት ስሜት ጊዜ መስጠት።"
            ),
            growthAreasEn = listOf(
                "1. Healthy Boundaries — Saying a clear no gently instead of over-giving.",
                "2. Grounding Dreams in Action — Breaking inspiration into daily concrete checklists.",
                "3. Separating Empathy from Overload — Supporting others without absorbing their pain.",
                "4. Structured Money Habits — Tracking budgets deliberately rather than drifting emotionally.",
                "5. Facing Tough Decisions — Addressing uncomfortable tasks early instead of postponing.",
                "6. Time Anchors — Using clear schedules to protect creative flow from lateness.",
                "7. Calming Emotional Waves — Anchoring heavy moods with movement and quiet routine.",
                "8. Self-Care Without Guilt — Honoring personal rest and needs equally with others."
            ),
            loveAm = "ለፒሰስ ፍቅር የልብ መግባባት፣ ታማኝነትና ጸጥ ያለ መተሳሰብ ነው። ለሚወዱት ሰው በጥልቀት ትጨነቃለህ፤ ነገር ግን ስሜትህን በውስጥ ከመደበቅ ይልቅ በግልጽ ማውራት ግንኙነቱን ያጸናዋል።",
            loveEn = "Pisces loves with soulful devotion, tenderness, and empathy. Expressing your quiet expectations openly turns unspoken care into lasting partnership.",
            careersAm = listOf(
                "የፈጠራ ሚዲያ፣ ቪዲዮ ኤዲቲንግ እና ዲዛይን",
                "ምክር፣ ጤና እና የማህበረሰብ ድጋፍ",
                "ትምህርት፣ ሥነ ጽሑፍ እና ትርጉም",
                "ውበት፣ ፋሽን፣ ሙዚቃ እና ሥነ ጥበብ",
                "በጥልቅ ትኩረት የሚሠሩ ቴክኒካዊና የንድፍ ሙያዎች"
            ),
            careersEn = listOf(
                "Creative Media, Video & Visual Design",
                "Counseling, Care & Community Support",
                "Teaching, Writing & Storytelling",
                "Music, Arts & Aesthetic Craft",
                "Focused Architecture & Thoughtful Technical Planning"
            ),
            moneyAm = "ፒሰስ ለሰዎች ለጋስ ስለሆነ የወርሃዊ በጀት እና የተለየ የቁጠባ መዝገብ መያዝ እጅግ አስፈላጊ ነው። (ማሳሰቢያ፡ ኮከብ የገንዘብ ትርፍ ዋስትና አይሰጥም)",
            moneyEn = "Pair generosity with automated monthly saving and written budgets (Reflective guidance only — no financial profit guarantee).",
            wellnessAm = "ለፒሰስ በቂ እንቅልፍ፣ በቂ ውሃ መጠጣት፣ የእግር ጤና እና ጸጥታ ያለው የማታ እረፍት እጅግ አስፈላጊ ናቸው። (አጠቃላይ የጤና ልምድ መመሪያ ብቻ — የህክምና ምርመራ አይደለም)",
            wellnessEn = "Consistent sleep, hydration, gentle walks, and evening calm keep sensitivity balanced (General wellness only — not medical diagnosis).",
            doItemsAm = listOf(
                "ሐሙስን ለዋና ዕቅድና መልካም ውይይት ተጠቀም",
                "ዛሬ አንድ የፈጠራ ወይም የቁጠባ እርምጃ ጻፍ",
                "ከጸጥታ ጋር ለ10 ደቂቃ አተነፋፈስ ውሰድ",
                "ለራስህ ግልጽ የሆነ የጊዜ ድንበር አስቀምጥ"
            ),
            doItemsEn = listOf(
                "Use Thursday for high-focus creative or collaborative tasks",
                "Write one clear measurable goal for today",
                "Take 10 calm breathing minutes by water or window light",
                "Protect a clear boundary around your evening rest"
            ),
            avoidItemsAm = listOf(
                "ያለ አቅም ለሁሉም ሰው እሺ ማለት",
                "በድካም ሰዓት ወሳኝ የገንዘብ ውሳኔ መውሰድ",
                "ትንሽ ጭንቀትን ለረጅም ጊዜ መደበቅ",
                "የራስን ዕቅድ ትቶ የሌሎችን ብቻ ማስቀደም"
            ),
            avoidItemsEn = listOf(
                "Saying yes to every request out of guilt",
                "Making impulsive money decisions while tired",
                "Ignoring quiet stress signals until exhausted",
                "Leaving important plans vague without dates"
            ),
            bestMatches = listOf("cancer", "scorpio", "taurus", "capricorn")
        )
    )

    fun getDossier(signId: String): ZodiacSignDossier =
        ZODIAC_DOSSIERS.firstOrNull { it.id.equals(signId, ignoreCase = true) } ?: ZODIAC_DOSSIERS.last()

    fun detectSignFromIsoDate(birthDateIso: String): String {
        val parts = birthDateIso.split("-")
        if (parts.size < 3) return "pisces"
        val m = parts[1].toIntOrNull() ?: return "pisces"
        val d = parts[2].toIntOrNull() ?: return "pisces"
        return when {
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
    }

    fun resolveSignId(birthDateIso: String, manualSignId: String?): String {
        if (!manualSignId.isNullOrBlank() && ZODIAC_DOSSIERS.any { it.id == manualSignId }) {
            return manualSignId
        }
        return detectSignFromIsoDate(birthDateIso)
    }

    fun resolveActiveSignId(manualSignId: String?, birthDateIso: String): String =
        resolveSignId(birthDateIso = birthDateIso, manualSignId = manualSignId)

    fun checkCuspAmbiguity(birthDateIso: String, birthTimeHHMM: String = "", birthCity: String = ""): CuspCheckResult {
        val day = birthDateIso.split("-").getOrNull(2)?.toIntOrNull() ?: 1
        val isNear = day in 18..23
        val hasTimeOrCity = birthTimeHHMM.isNotBlank() || birthCity.isNotBlank()
        return when {
            isNear && !hasTimeOrCity -> CuspCheckResult(
                isNearCusp = true,
                noteAm = "የትውልድ ቀንዎ በሁለት ኮከቦች መሸጋገሪያ (Cusp) አካባቢ ነው። ትክክለኛ የትውልድ ሰዓት እና ከተማ ባለመግባታቸው የፀሐይ ኮከብ በመሸጋገሪያ ሰዓት ሊለያይ ይችላል፤ ከታች በእጅ መምረጥ ይችላሉ።",
                noteEn = "Your birth date sits near a cusp boundary (18th–23rd). Without birth time/city, solar sign boundaries may vary — you may manually pick your sign below."
            )
            !hasTimeOrCity -> CuspCheckResult(
                isNearCusp = false,
                noteAm = "የትውልድ ሰዓትና ከተማ አማራጭ ናቸው፤ ቢያስገቡ የመሸጋገሪያ ትክክለኛነትን ያሻሽላሉ።",
                noteEn = "Birth time and city are optional; adding them refines cusp clarity."
            )
            else -> CuspCheckResult(
                isNearCusp = isNear,
                noteAm = "የትውልድ ሰዓት (${birthTimeHHMM.ifBlank { "—" }}) እና ከተማ (${birthCity.ifBlank { "—" }}) ተመዝግቧል።",
                noteEn = "Birth time (${birthTimeHHMM.ifBlank { "—" }}) and city (${birthCity.ifBlank { "—" }}) recorded."
            )
        }
    }

    fun isWithinEthiopianDaytimeWindow(hour24: Int, minute: Int = 0): Boolean {
        if (hour24 < 7 || hour24 > 21) return false
        if (hour24 == 21 && minute > 0) return false
        return true
    }

    fun clampHourToEthiopianWindow(hour24: Int, minute: Int = 0): ClampedEthiopianTime = when {
        hour24 < 7 -> ClampedEthiopianTime(7, 0, postponedToTomorrow = false)
        hour24 > 21 || (hour24 == 21 && minute > 0) -> ClampedEthiopianTime(7, 0, postponedToTomorrow = true)
        else -> ClampedEthiopianTime(hour24, minute, postponedToTomorrow = false)
    }

    fun currentEthiopianSlotIndex(): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Addis_Ababa"))
        val h = cal.get(Calendar.HOUR_OF_DAY)
        if (h < 7) return 0
        if (h >= 21) return 7
        return ((h - 7) / 2).coerceIn(0, 7)
    }

    fun todayIsoAddis(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Addis_Ababa"))
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun fnvHash(seed: String): Long {
        var h = 2166136261L
        for (ch in seed) {
            h = h xor ch.code.toLong()
            h = (h * 16777619L) and 0xFFFFFFFFL
        }
        return abs(h)
    }

    private fun parseDateCal(dateIso: String): Calendar {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Africa/Addis_Ababa"))
        val p = dateIso.split("-")
        if (p.size == 3) {
            val y = p[0].toIntOrNull()
            val m = p[1].toIntOrNull()
            val d = p[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31), 12, 0, 0)
            }
        }
        return cal
    }

    fun generateDailyHoroscope15(signId: String, dateIso: String = todayIsoAddis()): DailyHoroscope15 {
        val dossier = getDossier(signId)
        val h = fnvHash("$signId:$dateIso:daily15")
        val cal = parseDateCal(dateIso)
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sunday=1..Thursday=5..Saturday=7
        val isPiscesThu = dossier.id == "pisces" && dow == Calendar.THURSDAY

        val energyScore = if (isPiscesThu) 9 else 6 + (h % 4).toInt()
        val focusPct = (energyScore * 9 + ((h ushr 3) % 10).toInt()).coerceAtMost(98)

        val slotIdx = if (isPiscesThu) 1 else ((h ushr 5) % ETHIOPIAN_DAYTIME_SLOTS.size.toLong()).toInt()
        val rawSlot = ETHIOPIAN_DAYTIME_SLOTS[slotIdx]
        val colorIdx = ((h ushr 7) % dossier.colorsEn.size.toLong()).toInt()
        val luckyNumber = if (isPiscesThu) dossier.luckyNumbers.first()
        else dossier.luckyNumbers[((h ushr 9) % dossier.luckyNumbers.size.toLong()).toInt()]

        val purposesAm = listOf("ዋና ትኩረትና ሥራ", "የትምህርት እና ንባብ ጊዜ", "የቤተሰብ ውይይት", "ጸጥ ያለ የፈጠራ ማሰላሰል")
        val purposesEn = listOf("Focused Work", "Study & Reading", "Warm Conversation", "Quiet Creative Reflection")

        val luckySlot = EthiopianLuckyHourSlot(
            slotId = rawSlot.slotId,
            hour24 = rawSlot.hour24,
            ethiopianLabelAm = rawSlot.etHourLabelAm,
            ethiopianLabelEn = rawSlot.etHourLabelEn,
            gregorianLabel = rawSlot.gregLabel,
            purposeAm = purposesAm[slotIdx % 4],
            purposeEn = purposesEn[slotIdx % 4],
            score = if (isPiscesThu) 96 else 78 + ((h ushr 4) % 20).toInt(),
            actionAm = "በ${rawSlot.etHourLabelAm} ዋናውን ተግባርዎን በተረጋጋ መንፈስ ይጀምሩ።",
            actionEn = "Begin your top focus task smoothly at ${rawSlot.etHourLabelEn}."
        )

        val overviewsAm = listOf(
            "ዛሬ ለ${dossier.nameAm} የተረጋጋ ግንዛቤና ትክክለኛ እርምጃ የሚመጣበት ቀን ነው። ትናንሽ ጉዳዮችን በቅደም ተከተል ሲጨርሱ ውጤቱ ያስደስትዎታል።",
            "የዛሬው ጉልበት ትኩረትን ወደ ግል ግብ መመለስ ይጠይቃል። አዲስ ሃሳብ ካለዎት በማስታወሻ በመጻፍ ወደ ተግባር ያሸጋግሩት።",
            "በስሜትና በምክንያት መካከል መልካም ሚዛን የምታገኝበት ዕለት ነው። ቸኩሎ ከመወሰን ይልቅ አንድ ጊዜ ቆም ብሎ ማሰብ ይጠቅማል።"
        )
        val overviewsEn = listOf(
            "Today rewards calm awareness and steady follow-through for ${dossier.nameEn}. Finishing key steps in order brings peaceful satisfaction.",
            "Today's energy favors returning focus to one meaningful goal. Anchor new inspiration in a clear written checklist.",
            "Heart and logic cooperate smoothly today. Pausing briefly before major answers improves every outcome."
        )
        val oIdx = (h % overviewsAm.size.toLong()).toInt()

        return DailyHoroscope15(
            dateIso = dateIso,
            signId = dossier.id,
            energyScore = energyScore,
            focusPct = focusPct,
            overviewAm = if (isPiscesThu) "ሐሙስ ለፒሰስ (♓) የተለየ የውስጥ ግልጽነትና ተግባቢነት ቀን ነው። የሁለት ዓሣዎች ምልክት ሚዛን ዛሬ የፈጠራና የግንኙነት ሥራዎችን ያቀላጥፋል።" else overviewsAm[oIdx],
            overviewEn = if (isPiscesThu) "Thursday carries strong alignment for Pisces (♓). Intuition and practical execution flow smoothly together today." else overviewsEn[oIdx],
            loveAm = dossier.loveAm,
            loveEn = dossier.loveEn,
            workStudyAm = "በሥራና ትምህርት ዋና 1–2 ተግባራትን መርጠህ ${dossier.careersAm[(h % dossier.careersAm.size.toLong()).toInt()]} መስመር ላይ ትኩረት አድርግ።",
            workStudyEn = "Prioritize 1–2 high-value tasks today leaning into ${dossier.careersEn[(h % dossier.careersEn.size.toLong()).toInt()]}.",
            moneyAm = "${dossier.moneyAm} (ማሳሰቢያ፡ ትርፍ ወይም የገንዘብ ውጤት ዋስትና የለም)",
            moneyEn = "${dossier.moneyEn} (No financial profit guarantee)",
            emotionalAm = "ስሜታዊ ጉልበት፡ $energyScore/10 — ጸጥታና ግልጽ ትንፋሽ ቀኑን በሚዛን እንድትመራ ያግዙሃል።",
            emotionalEn = "Emotional steadiness: $energyScore/10 — unhurried breathing keeps perspective bright.",
            decisionAm = "ከመወሰንህ በፊት ዋናውን ዓላማ ፈትሽ፤ ለጥያቄዎች ግልጽና ሰላማዊ መልስ ስጥ።",
            decisionEn = "Check alignment with your main goal before committing; give clear, calm answers.",
            luckyNumber = luckyNumber,
            luckyColorAm = dossier.colorsAm[colorIdx],
            luckyColorEn = dossier.colorsEn[colorIdx],
            luckyColorHex = dossier.colorHexes.getOrElse(colorIdx) { 0xFF2DD4BF },
            luckyHourSlot = luckySlot,
            relationshipToneAm = if (isPiscesThu) "ሞቅ ያለ፣ መተሳሰብና ግልጽ መግባባት" else "ሰላማዊ፣ ታጋሽ እና መከባበር",
            relationshipToneEn = if (isPiscesThu) "Warm, empathetic, and open" else "Calm, patient, and respectful",
            todoAm = dossier.doItemsAm[(h % dossier.doItemsAm.size.toLong()).toInt()],
            todoEn = dossier.doItemsEn[(h % dossier.doItemsEn.size.toLong()).toInt()],
            avoidAm = dossier.avoidItemsAm[((h ushr 2) % dossier.avoidItemsAm.size.toLong()).toInt()],
            avoidEn = dossier.avoidItemsEn[((h ushr 2) % dossier.avoidItemsEn.size.toLong()).toInt()],
            eveningReflectionAm = "ማታ ላይ ዛሬ የተማርከውን አንድ መልካም ነገር እና ለነገ የተዘጋጀ አንድ ግብ አስታውስ።",
            eveningReflectionEn = "In the evening, note one thing that went well today and one calm focus for tomorrow.",
            affirmationAm = "“በ${dossier.nameAm} ጥንካሬዬ የተረጋጋ እርምጃ እና መልካም ሚዛን እመራለሁ።”",
            affirmationEn = "“Through my ${dossier.nameEn} strengths, I move with calm purpose and clarity.”"
        )
    }

    fun generateWeeklyGuide(signId: String): List<WeeklyGuideDay> {
        val dossier = getDossier(signId)
        val specs = listOf(
            Triple(Calendar.MONDAY, "ሰኞ", "Monday"),
            Triple(Calendar.TUESDAY, "ማክሰኞ", "Tuesday"),
            Triple(Calendar.WEDNESDAY, "ረቡዕ", "Wednesday"),
            Triple(Calendar.THURSDAY, "ሐሙስ", "Thursday"),
            Triple(Calendar.FRIDAY, "አርብ", "Friday"),
            Triple(Calendar.SATURDAY, "ቅዳሜ", "Saturday"),
            Triple(Calendar.SUNDAY, "እሁድ", "Sunday")
        )
        val focusPoolAm = listOf("አዲስ ሳምንት ማደራጀት", "ተግባራዊ ግስጋሴ", "መረጃና ውይይት", "ዋና ሥራ መፈጸም", "ማጠቃለያና ግንኙነት", "ቤተሰብና እረፍት", "መንፈሳዊ ዕረፍትና ዝግጅት")
        val focusPoolEn = listOf("Organizing the week", "Steady execution", "Dialogue & learning", "Milestone push", "Review & connection", "Home & hobbies", "Quiet rest & planning")

        return specs.mapIndexed { idx, (calDow, am, en) ->
            val isPower = en.equals(dossier.luckyDayEn, ignoreCase = true)
            val h = fnvHash("$signId:week:$calDow")
            WeeklyGuideDay(
                weekdayIndex = calDow,
                dayAm = am,
                dayEn = en,
                focusAm = if (isPower) "የሳምንቱ ከፍተኛ ዕለት ($am) — ለዋና ዕቅድ፣ ለግንኙነት እና ለፈጠራ ተግባር ምርጥ ነው (ባህላዊ ማሰላሰያ)።" else focusPoolAm[idx],
                focusEn = if (isPower) "Traditional Power Day ($en) — Ideal for meaningful plans, creative focus, and calm progress." else focusPoolEn[idx],
                energy = if (isPower) 10 else 6 + ((h + idx) % 4).toInt(),
                isPowerDay = isPower
            )
        }
    }

    fun generateMonthlyGuide(signId: String, monthKey: String = todayIsoAddis().take(7)): MonthlyGuideDossier {
        val dossier = getDossier(signId)
        val h = fnvHash("$signId:$monthKey:month")
        val isPisces = dossier.id == "pisces"
        return MonthlyGuideDossier(
            monthKey = monthKey,
            themeAm = if (isPisces) "የሰላም፣ የጥበባዊ ፈጠራ እና የግልጽ ድንበር ወር" else "${dossier.nameAm} — የተረጋጋ እድገትና ሚዛን ወር",
            themeEn = if (isPisces) "Month of Serene Creativity, Intuition & Healthy Boundaries" else "${dossier.nameEn} — Steady Growth & Intentional Focus",
            mainGoalAm = "በወሩ መጨረሻ የሚታይ አንድ ዋና ግብ (ቁጠባ፣ ትምህርት ወይም ፕሮጀክት) በተከታታይ ማጠናቀቅ።",
            mainGoalEn = "Complete one concrete milestone by month-end across savings, learning, or creative craft.",
            workActionAm = "በየሳምንቱ ${dossier.luckyDayAm} ዋና ሥራዎችን አደራጅተህ መፈጸም።",
            workActionEn = "Schedule primary deep-work reviews every ${dossier.luckyDayEn}.",
            moneyActionAm = "ከወጪ በፊት የቁጠባ ድርሻን ለይቶ መመዝገብ (የባህላዊ ዕቅድ መመሪያ ብቻ)።",
            moneyActionEn = "Log savings allocations before discretionary spending (tracking guidance only).",
            relationshipActionAm = "በግልጽ ማዳመጥና ለቤተሰብ/ወዳጅ የጥራት ጊዜ መስጠት።",
            relationshipActionEn = "Protect unhurried quality time with loved ones and speak expectations kindly.",
            growthActionAm = dossier.growthAreasAm[(h % dossier.growthAreasAm.size.toLong()).toInt()],
            growthActionEn = dossier.growthAreasEn[(h % dossier.growthAreasEn.size.toLong()).toInt()],
            luckyNumbers = dossier.luckyNumbers,
            colorsAm = dossier.colorsAm,
            colorsEn = dossier.colorsEn,
            reminderDays = listOf(3, 7, 12, 21, 28)
        )
    }

    fun generateLuckyNumbersReport(signId: String, dateIso: String = todayIsoAddis()): LuckyNumbersReport {
        val dossier = getDossier(signId)
        val h = fnvHash("$signId:$dateIso:nums")
        val cal = parseDateCal(dateIso)
        val dowIdx = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        val base = dossier.luckyNumbers
        val primary = base[((dowIdx + h) % base.size.toLong()).toInt()]
        val secondary = base[((dowIdx + 1 + (h ushr 3)) % base.size.toLong()).toInt()]
        val dayNum = cal.get(Calendar.DAY_OF_MONTH)
        val supporting = 1 + ((primary + secondary + dayNum + ((h ushr 6) % 10L).toInt()) % 27)
        val weekdaysAm = listOf("እሁድ", "ሰኞ", "ማክሰኞ", "ረቡዕ", "ሐሙስ", "አርብ", "ቅዳሜ")
        val weekdaysEn = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        return LuckyNumbersReport(
            dateIso = dateIso,
            primary = primary,
            secondary = secondary,
            supporting = supporting,
            traditionalSet = base,
            weekdayAm = weekdaysAm[dowIdx],
            weekdayEn = weekdaysEn[dowIdx],
            explanationAm = "ለ${dossier.nameAm} በባህላዊ ትርጓሜ ${base.joinToString("፣ ")} የሚታወቁ ቁጥሮች ሲሆኑ የዛሬው ቀን ከ$primary ጋር ይጣጣማል። ማሳሰቢያ፡ ለሎተሪ ወይም ለቁማር አይውልም።",
            explanationEn = "Traditional numbers for ${dossier.nameEn} are ${base.joinToString(", ")}; today highlights $primary for personal reflection. Not for gambling or lotteries."
        )
    }

    fun generateLuckyDaysReport(signId: String): List<LuckyDayEvaluation> {
        val dossier = getDossier(signId)
        val weekdaysAm = listOf("እሁድ", "ሰኞ", "ማክሰኞ", "ረቡዕ", "ሐሙስ", "አርብ", "ቅዳሜ")
        val weekdaysEn = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        val now = Calendar.getInstance(TimeZone.getTimeZone("Africa/Addis_Ababa"))
        val curDowIdx = (now.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)

        return (0..6).map { dowIdx ->
            val en = weekdaysEn[dowIdx]
            val am = weekdaysAm[dowIdx]
            val delta = (dowIdx - curDowIdx + 7) % 7
            val target = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, delta) }
            val iso = "%04d-%02d-%02d".format(
                target.get(Calendar.YEAR),
                target.get(Calendar.MONTH) + 1,
                target.get(Calendar.DAY_OF_MONTH)
            )
            val dateNum = target.get(Calendar.DAY_OF_MONTH)
            val isBest = en.equals(dossier.luckyDayEn, ignoreCase = true)
            val h = fnvHash("$signId:$dowIdx:luckday")
            val colIdx = dowIdx % dossier.colorsEn.size
            val recNum = dossier.luckyNumbers[dowIdx % dossier.luckyNumbers.size]
            LuckyDayEvaluation(
                weekdayIndex = dowIdx + 1,
                dayAm = am,
                dayEn = en,
                nextDateIso = iso,
                dateNumber = dateNum,
                categoryAm = if (isBest) "ዋና የዕድል ቀን (ባህላዊ)" else if (dowIdx == 0 || dowIdx == 6) "የእረፍት እና ቤተሰብ ቀን" else "የተግባር እና መደበኛ ቀን",
                categoryEn = if (isBest) "Primary Lucky Day (Traditional)" else if (dowIdx == 0 || dowIdx == 6) "Rest & Family Day" else "Focused Work Day",
                score = if (isBest) 96 else 68 + (h % 22).toInt(),
                isTraditionalBest = isBest,
                recommendedNumber = recNum,
                colorAm = dossier.colorsAm[colIdx],
                colorEn = dossier.colorsEn[colIdx],
                colorHex = dossier.colorHexes.getOrElse(colIdx) { 0xFF2DD4BF },
                actionAm = if (isBest) "ዋና እቅዶችን፣ የፈጠራ ስራንና መልካም ውይይቶችን በ$am ማካሄድ ይመከራል።" else "ቀኑን በቀላል ቅደም ተከተልና በታቀደ ሰዓት ይምሩ።",
                actionEn = if (isBest) "Prioritize creative milestones and meaningful conversations on $en." else "Follow a steady checklist and calm pacing on $en.",
                warningAm = if (isBest) "ከመጠን ያለፈ ቃል አለመግባት" else "ድካም ሲሰማ እረፍት መውሰድ",
                warningEn = if (isBest) "Avoid overcommitting your calendar" else "Take breaks before fatigue builds",
                shortMessageAm = "$am ($iso) · ቀለም ${dossier.colorsAm[colIdx]} · ቁጥር $recNum",
                shortMessageEn = "$en ($iso) · Color ${dossier.colorsEn[colIdx]} · No. $recNum"
            )
        }.sortedByDescending { it.score }
    }

    fun generateLuckyHoursReport(signId: String, dateIso: String = todayIsoAddis()): List<EthiopianLuckyHourSlot> {
        val dossier = getDossier(signId)
        val purposesAm = listOf(
            "የጧት ዝግጅትና ዕቅድ", "ጥልቅ ሥራና ውሳኔ", "ንባብና ትምህርት", "ግንኙነትና ቤተሰብ",
            "የፈጠራ ሥራ", "ግምገማና ማጠናቀቅ", "ጸጥ ያለ ውይይት", "የማታ ማሰላሰያና ዝግጅት"
        )
        val purposesEn = listOf(
            "Morning Planning & Intent", "Deep Work & Key Tasks", "Study & Clarity", "Midday Collaboration",
            "Creative Expression", "Task Wrap-Up", "Calm Evening Connection", "Night Reflection & Reset"
        )
        return ETHIOPIAN_DAYTIME_SLOTS.mapIndexed { i, slot ->
            val h = fnvHash("$signId:$dateIso:${slot.slotId}")
            val boost = if (i == 1 && dossier.id == "pisces") 18 else 0
            val score = (74 + ((h + boost) % 25).toInt()).coerceAtMost(99)
            EthiopianLuckyHourSlot(
                slotId = slot.slotId,
                hour24 = slot.hour24,
                ethiopianLabelAm = slot.etHourLabelAm,
                ethiopianLabelEn = slot.etHourLabelEn,
                gregorianLabel = slot.gregLabel,
                purposeAm = purposesAm[i],
                purposeEn = purposesEn[i],
                score = score,
                actionAm = "${dossier.nameAm} በ${slot.etHourLabelAm} (${purposesAm[i]}) ላይ ትኩረት ማድረግ ይመከራል።",
                actionEn = "Optimal Ethiopian Time window for ${purposesEn[i].lowercase()}."
            )
        }
    }

    fun computeCompatibility(signAId: String, signBId: String): ZodiacCompatibilityResult {
        val a = getDossier(signAId)
        val b = getDossier(signBId)
        val sameElement = a.elementEn == b.elementEn
        val isNaturalBest = a.bestMatches.contains(b.id) || b.bestMatches.contains(a.id)
        val complementary = (a.elementEn == "Water" && b.elementEn == "Earth") ||
            (a.elementEn == "Earth" && b.elementEn == "Water") ||
            (a.elementEn == "Fire" && b.elementEn == "Air") ||
            (a.elementEn == "Air" && b.elementEn == "Fire")

        val h = fnvHash("${a.id}:${b.id}:compat")
        val score = when {
            a.id == b.id -> 86
            isNaturalBest -> 90 + (h % 8).toInt()
            sameElement -> 84 + (h % 9).toInt()
            complementary -> 78 + (h % 10).toInt()
            else -> 64 + (h % 14).toInt()
        }.coerceAtMost(98)

        return ZodiacCompatibilityResult(
            score = score,
            harmonyAm = when {
                score >= 85 -> "ከፍተኛ ተፈጥሯዊ ስምምነት (መዝናኛና ባህላዊ ግምት)"
                score >= 75 -> "መልካም መደጋገፍና መማማር"
                else -> "ትዕግሥትና ግልጽ ውይይት የሚጠይቅ ሚዛን"
            },
            harmonyEn = when {
                score >= 85 -> "High Natural Harmony (Cultural estimate)"
                score >= 75 -> "Balanced & Complementary Resonance"
                else -> "Growth-Oriented — Needs Clear Communication"
            },
            loveToneAm = "${a.nameAm} እና ${b.nameAm} ስሜትን በአክብሮት ሲለዋወጡ ሞቅ ያለ መተሳሰብ ይገነባሉ።",
            loveToneEn = "${a.nameEn} and ${b.nameEn} build warmth when kindness and direct honesty meet.",
            friendshipAm = "በውይይትና በጋራ ትዝታ መደጋገፍ የሚችል ወዳጅነት።",
            friendshipEn = "Supportive companionship through shared interests and trust.",
            workAm = "በሥራ ላይ ሃሳብንና ተግባራዊ ዕቅድን ሲያጣምሩ ውጤታማ ቡድን ይፈጥራሉ።",
            workEn = "Strong teamwork when creative ideas align with clear checklists.",
            strengthsAm = "መከባበር፣ ስሜታዊ መረዳዳት እና የረጅም ጊዜ መደጋገፍ።",
            strengthsEn = "Mutual care, loyalty, and complementary perspectives.",
            challengesAm = "የግል ፍላጎትን ሳይናገሩ መቆየት ወይም በፍጥነት መለያየት።",
            challengesEn = "Pacing differences or keeping expectations unspoken.",
            tipsAm = "ለውይይት ሰላማዊ ጊዜ መምረጥ እና የተለየ አመለካከትን እንደ ጥንካሬ መቁጠር።",
            tipsEn = "Set calm check-ins and value each other’s different rhythm."
        )
    }

    fun buildExpandedNotificationSummary(signId: String, userName: String, isAm: Boolean): String {
        val dossier = getDossier(signId)
        val daily = generateDailyHoroscope15(signId)
        val nums = generateLuckyNumbersReport(signId)
        val bestDay = generateLuckyDaysReport(signId).firstOrNull()
        val hourSlot = daily.luckyHourSlot
        val greet = if (userName.isNotBlank()) userName else if (isAm) "ወዳጄ" else "Friend"
        return if (isAm) {
            buildString {
                appendLine("ሰላም $greet! የዛሬው ${dossier.symbol} ${dossier.nameAm} መመሪያ፦")
                appendLine("1. ኮከብ፦ ${dossier.nameAm} (${dossier.symbol})")
                appendLine("2. አጭር መልዕክት፦ ${daily.overviewAm}")
                appendLine("3. ዋና ትኩረት፦ ${daily.workStudyAm}")
                appendLine("4. የዕድል ቁጥር፦ ${nums.primary} (${nums.traditionalSet.joinToString(", ")})")
                appendLine("5. የዕድል ቀለም፦ ${daily.luckyColorAm}")
                appendLine("6. የዕድል ቀን፦ ${bestDay?.dayAm ?: dossier.luckyDayAm}")
                appendLine("7. የዕድል ሰዓት (ET)፦ ${hourSlot.ethiopianLabelAm} (${hourSlot.gregorianLabel})")
                appendLine("8. ግንኙነት/ፍቅር፦ ${daily.relationshipToneAm}")
                appendLine("9. ሥራ/ትምህርት፦ ${daily.workStudyAm}")
                appendLine("10. ዛሬ ማድረግ፦ ${daily.todoAm}")
                appendLine("11. ዛሬ መጠንቀቅ፦ ${daily.avoidAm}")
            }
        } else {
            buildString {
                appendLine("Hello $greet! Today's ${dossier.symbol} ${dossier.nameEn} Guide:")
                appendLine("1. Sign: ${dossier.nameEn} (${dossier.symbol})")
                appendLine("2. Message: ${daily.overviewEn}")
                appendLine("3. Main Focus: ${daily.workStudyEn}")
                appendLine("4. Lucky Number: ${nums.primary} (${nums.traditionalSet.joinToString(", ")})")
                appendLine("5. Lucky Color: ${daily.luckyColorEn}")
                appendLine("6. Lucky Day: ${bestDay?.dayEn ?: dossier.luckyDayEn}")
                appendLine("7. Lucky Hour (ET): ${hourSlot.ethiopianLabelEn} (${hourSlot.gregorianLabel})")
                appendLine("8. Relationship Tone: ${daily.relationshipToneEn}")
                appendLine("9. Work/Study: ${daily.workStudyEn}")
                appendLine("10. Today's To-Do: ${daily.todoEn}")
                appendLine("11. Watch Out: ${daily.avoidEn}")
            }
        }
    }
}
