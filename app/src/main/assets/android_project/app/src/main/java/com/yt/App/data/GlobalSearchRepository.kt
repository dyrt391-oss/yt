package com.yt.App.data

import com.yt.App.util.EthiopianCalendarUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min

data class GlobalSearchResult(
    val id: String,
    val category: String, // "Navigation", "Servey", "Yibe", "YouTube"
    val subCategory: String,
    val title: String,
    val subtitle: String,
    val routeName: String,
    val purchaseDomain: String? = null,
    val score: Int = 100
)

data class DashboardLiveSummary(
    val drawPlanCount: Int = 0,
    val estimateCount: Int = 0,
    val pdfFormCount: Int = 0,
    val bankCount: Int = 0,
    val emailCount: Int = 0,
    val socialCount: Int = 0,
    val recipeCount: Int = 0,
    val gymSessionCount: Int = 0,
    val pendingPurchaseCount: Int = 0,
    val asbezaCount: Int = 0,
    val activeAlarmsCount: Int = 0,
    val netSavingsBalance: Double = 0.0,
    val monthlySavingsTarget: Double = 0.0,
    val youtubeRecordCount: Int = 0,
    val youtubeVideoCount: Int = 0,
    val recentActivities: List<String> = emptyList()
)

object GlobalSearchRepository {

    private data class NavEntry(
        val id: String,
        val subCat: String,
        val title: String,
        val subtitle: String,
        val keywords: String,
        val routeName: String,
        val domain: String? = null
    )

    private val NAV_ENTRIES = listOf(
        NavEntry("nav_drawplan", "Servey", "1 / DRAWPLAN (2D/3D CAD)", "Site Plan, 2D Floor Plan & 3D Studio", "drawplan cad 2d 3d floor plan wall room door", "SERVEY_DRAWPLAN"),
        NavEntry("nav_val", "Servey", "ግምት (Yt/survey/ግምት/)", "ሀ(3) & ለ(9) · AUTO/MANUAL · % Land Value & A4 PDF", "ግምት estimation survey land value percent a4 pdf auto manual", "SERVEY_VALUATION"),
        NavEntry("nav_forms", "ቅፅ", "ቅፅ (PDF Forms Manager)", "YT / ቅፅ · Categorized PDFs, Rotate/Split/Merge & Preview", "pdf forms manager yt rotate split merge ቅፅ", "SERVEY_FORMS_PDF"),
        NavEntry("nav_land_admin", "Servey", "የከተማ መሬት አስተዳደር አገልግሎት/", "Service Records, Holding, House Map, Old-to-Lease & Site Plan", "land admin urban service records holding map site lease የከተማ መሬት አስተዳደር", "SERVEY_LAND_ADMIN"),
        NavEntry("nav_calc", "Servey", "Scientific Calculator", "DEG/RAD, Memory & History", "calculator scientific math sin cos tan log", "SERVEY_CALC"),
        NavEntry("nav_hold", "Servey", "የይዞታ ማረጋገጫ አሰጣጥ", "12-Step Holding Verification Guide", "holding verification 12 steps የይዞታ ማረጋገጫ", "SERVEY_HOLDING"),
        NavEntry("nav_house_map", "Servey", "የቤት ካርታ አሰጣጥ", "12 Steps, Cadastral Text Spec & Print Shop Rule", "house map print shop cadastral የቤት ካርታ", "SERVEY_HOUSE_MAP"),
        NavEntry("nav_old_lease", "Servey", "ነባር ይዞታ ወደ ሊዝ የመዞር አግባብ", "Rights Transition & Transfer Principles", "old holding to lease transition principles ነባር ወደ ሊዝ", "SERVEY_OLD_TO_LEASE"),
        NavEntry("nav_site_plan", "Servey", "የከተማ ቦታ የይዞታ ሳይት አሰጣጥ", "Inspection, Preparation & Verification Checklist", "site plan inspection verification print ሳይት ፕላን", "SERVEY_SITE_PLAN"),
        NavEntry("nav_lease", "Servey", "ቀጠና የሊዝ አመት", "Ethiopian Urban Lease Zone Table", "lease zone year table ቀጠና የሊዝ አመት", "SERVEY_LEASE"),
        NavEntry("nav_zone", "Servey", "የቀጠና ምደባ (10 Categories)", "Amharic & English Zoning Codes", "zoning classification codes የቀጠና ምደባ", "SERVEY_ZONING"),
        NavEntry("nav_savings", "Yibe", "ቁጠባ (Savings & Budget)", "12 Ethiopian Months, Transactions & Alarms", "savings budget income expense ቁጠባ", "SAVINGS"),
        NavEntry("nav_monthly", "Yibe", "ወርሃዊ መከታተያ (Monthly Tracker)", "Calendar Activity, Daily Logs & Goals", "monthly tracker calendar goals ወርሃዊ መከታተያ", "MONTHLY_TRACKER"),
        NavEntry("nav_astro", "Yibe", "ኮከብ (Astrology & 2027)", "Zodiac Profile, Career & Outlooks", "astrology horoscope zodiac ኮከብ", "ASTROLOGY"),
        NavEntry("nav_recipes", "Yibe", "ምግብ · የምግብ አሰራር", "34 Ethiopian Recipes & Timers", "recipes cooking ingredients ethiopian food ምግብ", "RECIPES"),
        NavEntry("nav_bank", "Yibe", "Bank Acc/", "Encrypted Account, Passbook Photos & ATM PIN Vault", "bank account atm pin mobile banking passbook", "BANK_LIST"),
        NavEntry("nav_id_card", "Yibe", "መታወቂያ (ID Card Vault)", "National, Kebele & Passport ID Front/Back Photos", "id card metawokia identity front back national passport kebele", "ID_CARD"),
        NavEntry("nav_email", "Yibe", "Email & Social Media/", "Email Accounts, Linked Social Media & Compose Drafts", "email mail social tiktok youtube instagram telegram facebook password compose", "EMAIL_LIST"),
        NavEntry("nav_gym", "Yibe", "GYM/", "3-Round Workout Engine & History", "gym workout exercise timer rounds", "GYM_HOME"),
        NavEntry("nav_sched", "Yibe", "የቀን ውሎ/", "Weekly & Daily Time Slot Planner", "daily schedule timeline routine የቀን ውሎ", "DAILY_SCHEDULE"),
        NavEntry("nav_asbeza", "Yibe", "asbeza/", "Grocery Quantity Checklist", "asbeza grocery market shopping", "ASBEZA"),
        NavEntry("nav_furn", "Yibe", "የሚገዙ እቃ / ፈርኒቸር", "Furniture Shopping List", "furniture purchase shopping ፈርኒቸር", "PURCHASE_LIST", "furniture"),
        NavEntry("nav_home_g", "Yibe", "የሚገዙ እቃ / የቤት እቃ", "Home Goods Shopping List", "home goods shopping የቤት እቃ", "PURCHASE_LIST", "home_goods"),
        NavEntry("nav_cloth", "Yibe", "የሚገዙ ልብሶች/", "Clothing Purchase Tracker", "clothing purchase shopping ልብሶች", "PURCHASE_LIST", "clothing"),
        NavEntry("nav_cosm", "Yibe", "cosmotics/", "Cosmetics Purchase Tracker", "cosmetics purchase beauty", "PURCHASE_LIST", "cosmotics"),
        NavEntry("nav_food", "Yibe", "food/", "Food Inventory & Purchases", "food pantry shopping", "PURCHASE_LIST", "food"),
        NavEntry("nav_yt_rec", "YouTube", "YouTube / record/", "Amharic PDF, AI Recap, Auto-Pause Teleprompter & Audio Studio", "youtube record pdf teleprompter recap voice", "YOUTUBE_RECORD"),
        NavEntry("nav_yt_vid", "YouTube", "YouTube / Video edit/", "8-Track Video Timeline, Templates T1-T4 & MP4 Export", "youtube video edit 8-track timeline sfx mp4", "YOUTUBE_VIDEO_EDIT"),
        NavEntry("nav_notif", "System", "Notification Center", "Unified GYM & Savings Alarms & Permissions", "notifications alarms reminders exact alarm", "NOTIFICATION_CENTER"),
        NavEntry("nav_settings", "System", "Settings & Data Center", "App Lock, Theme, Backup/Restore & Integrity Check", "settings security backup restore theme cache lock", "SETTINGS_DATA")
    )

    suspend fun loadDashboardSummary(db: YtDatabase): DashboardLiveSummary = withContext(Dispatchers.IO) {
        val rdb = db.readableDatabase
        fun count(sql: String): Int {
            return try {
                rdb.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            } catch (_: Exception) {
                0
            }
        }
        fun sumDouble(sql: String): Double {
            return try {
                rdb.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getDouble(0) else 0.0 }
            } catch (_: Exception) {
                0.0
            }
        }

        val deposits = sumDouble("SELECT COALESCE(SUM(amount), 0) FROM savings_records WHERE type IN ('deposit', 'income')")
        val expenses = sumDouble("SELECT COALESCE(SUM(amount), 0) FROM savings_records WHERE type NOT IN ('deposit', 'income')")
        val recent = mutableListOf<String>()

        try {
            rdb.rawQuery("SELECT name FROM drawplan_projects ORDER BY updatedAt DESC LIMIT 2", null).use { c ->
                while (c.moveToNext()) recent.add("DrawPlan: ${c.getString(0)}")
            }
            rdb.rawQuery("SELECT ownerName, documentNumber, finalResult FROM survey_estimations ORDER BY updatedAt DESC LIMIT 2", null).use { c ->
                while (c.moveToNext()) {
                    val owner = c.getString(0).ifBlank { c.getString(1).ifBlank { "ግምት" } }
                    recent.add("ግምት: $owner (${c.getDouble(2).toLong()} ብር)")
                }
            }
            rdb.rawQuery("SELECT title FROM youtube_record_projects ORDER BY updatedAt DESC LIMIT 2", null).use { c ->
                while (c.moveToNext()) recent.add("Record Studio: ${c.getString(0)}")
            }
            rdb.rawQuery("SELECT title FROM youtube_video_projects ORDER BY updatedAt DESC LIMIT 2", null).use { c ->
                while (c.moveToNext()) recent.add("Video Edit: ${c.getString(0)}")
            }
            rdb.rawQuery("SELECT dayName, durationSeconds FROM gym_sessions ORDER BY completedAt DESC LIMIT 1", null).use { c ->
                if (c.moveToFirst()) recent.add("GYM: ${c.getString(0)} (${c.getInt(1)}s)")
            }
        } catch (_: Exception) {}

        DashboardLiveSummary(
            drawPlanCount = count("SELECT COUNT(*) FROM drawplan_projects"),
            estimateCount = count("SELECT COUNT(*) FROM survey_estimations"),
            pdfFormCount = count("SELECT COUNT(*) FROM pdf_forms_meta"),
            bankCount = count("SELECT COUNT(*) FROM bank_accounts"),
            emailCount = count("SELECT COUNT(*) FROM email_accounts"),
            socialCount = count("SELECT COUNT(*) FROM social_accounts"),
            recipeCount = count("SELECT COUNT(*) FROM ethiopian_recipes"),
            gymSessionCount = count("SELECT COUNT(*) FROM gym_sessions"),
            pendingPurchaseCount = count("SELECT COUNT(*) FROM purchase_items WHERE purchased = 0"),
            asbezaCount = count("SELECT COUNT(*) FROM asbeza_items"),
            activeAlarmsCount = count("SELECT COUNT(*) FROM gym_alarms WHERE enabled = 1") +
                count("SELECT COUNT(*) FROM savings_alarms WHERE enabled = 1"),
            netSavingsBalance = deposits - expenses,
            monthlySavingsTarget = sumDouble("SELECT COALESCE(SUM(monthlySavings), 0) FROM savings_months"),
            youtubeRecordCount = count("SELECT COUNT(*) FROM youtube_record_projects"),
            youtubeVideoCount = count("SELECT COUNT(*) FROM youtube_video_projects"),
            recentActivities = recent.take(6)
        )
    }

    suspend fun searchDatabase(
        db: YtDatabase,
        rawQuery: String,
        categoryFilter: String = "ALL",
        limit: Int = 50
    ): List<GlobalSearchResult> = withContext(Dispatchers.IO) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val results = mutableListOf<GlobalSearchResult>()

        // 1. Navigation shortcuts
        NAV_ENTRIES.forEach { nav ->
            val score = matchScore(q, "${nav.title} ${nav.subtitle} ${nav.keywords}")
            if (score > 0) {
                results.add(
                    GlobalSearchResult(
                        id = nav.id,
                        category = nav.subCat,
                        subCategory = "Section",
                        title = nav.title,
                        subtitle = nav.subtitle,
                        routeName = nav.routeName,
                        purchaseDomain = nav.domain,
                        score = score + 10
                    )
                )
            }
        }

        val rdb = db.readableDatabase

        // 2. DrawPlan Projects
        try {
            rdb.rawQuery("SELECT id, name, category, description, locationText FROM drawplan_projects", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    val cat = c.getString(2)
                    val desc = c.getString(3)
                    val loc = c.getString(4)
                    val s = matchScore(q, "$name $cat $desc $loc")
                    if (s > 0) {
                        results.add(GlobalSearchResult("dp_${c.getLong(0)}", "Servey", "DrawPlan Project", name, "$cat · $desc", "SERVEY_DRAWPLAN", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 3. Yt/survey/ግምት Estimations
        try {
            rdb.rawQuery("SELECT id, ownerName, address, houseType, documentNumber, finalResult FROM survey_estimations", null).use { c ->
                while (c.moveToNext()) {
                    val owner = c.getString(1)
                    val addr = c.getString(2)
                    val ht = c.getString(3)
                    val docNo = c.getString(4)
                    val s = matchScore(q, "$owner $addr $ht $docNo")
                    if (s > 0) {
                        results.add(
                            GlobalSearchResult(
                                id = "gimt_${c.getLong(0)}",
                                category = "Servey",
                                subCategory = "ግምት (Estimation)",
                                title = owner.ifBlank { docNo.ifBlank { "ግምት #${c.getLong(0)}" } },
                                subtitle = "$addr · ${c.getDouble(5).toLong()} ብር",
                                routeName = "SERVEY_VALUATION",
                                score = s + 5
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        // 4. PDF Forms Meta
        try {
            rdb.rawQuery("SELECT id, name, category, tag, notes FROM pdf_forms_meta", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    val cat = c.getString(2)
                    val tag = c.getString(3)
                    val notes = c.getString(4)
                    val s = matchScore(q, "$name $cat $tag $notes")
                    if (s > 0) {
                        results.add(GlobalSearchResult("pdf_${c.getLong(0)}", "ቅፅ", "PDF Form", name, "$cat · $tag", "SERVEY_FORMS_PDF", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 5. Canonical Zoning & Lease Tables
        ServeyCanonicalData.zoningCategories.forEach { cat ->
            val joined = cat.rows.joinToString(" ") { "${it.amharic} ${it.english} ${it.code}" }
            val s = matchScore(q, "${cat.amharicTitle} ${cat.englishTitle} $joined")
            if (s > 0) {
                results.add(GlobalSearchResult("z_${cat.number}", "Servey", "Zoning Code", "${cat.number}. ${cat.amharicTitle}", cat.englishTitle, "SERVEY_ZONING", score = s))
            }
        }
        ServeyCanonicalData.leaseTable.forEachIndexed { i, row ->
            val s = matchScore(q, "${row.zone} ${row.category1} ${row.category2} ${row.leaseYear}")
            if (s > 0) {
                results.add(GlobalSearchResult("l_$i", "Servey", "Lease Zone", "${row.zone} (${row.leaseYear} yrs)", "${row.category1} · ${row.zonePrice}", "SERVEY_LEASE", score = s))
            }
        }

        // 6. Bank Names ONLY (strictly never search or expose ATM PIN, Mobile Password, or Account Number)
        try {
            rdb.rawQuery("SELECT id, bankName, note FROM bank_accounts", null).use { c ->
                while (c.moveToNext()) {
                    val bName = c.getString(1)
                    val note = c.getString(2)
                    val s = matchScore(q, "$bName $note")
                    if (s > 0) {
                        results.add(GlobalSearchResult("bank_${c.getLong(0)}", "Yibe", "Bank", bName, "Protected Vault Account", "BANK_LIST", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 7. Email Names & Addresses ONLY (never passwords)
        try {
            rdb.rawQuery("SELECT id, emailName, emailAddress, note FROM email_accounts", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    val addr = c.getString(2)
                    val note = c.getString(3)
                    val s = matchScore(q, "$name $addr $note")
                    if (s > 0) {
                        results.add(GlobalSearchResult("em_${c.getLong(0)}", "Yibe", "Email", name.ifBlank { addr }, addr, "EMAIL_LIST", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 7b. Social Media Accounts ONLY (never passwords)
        try {
            rdb.rawQuery("SELECT id, platform, accountName, usernameOrEmail, note FROM social_accounts", null).use { c ->
                while (c.moveToNext()) {
                    val plat = c.getString(1)
                    val accName = c.getString(2)
                    val user = c.getString(3)
                    val note = c.getString(4)
                    val s = matchScore(q, "$plat $accName $user $note")
                    if (s > 0) {
                        results.add(GlobalSearchResult("soc_${c.getLong(0)}", "Yibe", "Social ($plat)", accName.ifBlank { user }, user, "EMAIL_LIST", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 8. Purchases & Asbeza
        try {
            rdb.rawQuery("SELECT id, domain, name, quantity, note FROM purchase_items", null).use { c ->
                while (c.moveToNext()) {
                    val dom = c.getString(1)
                    val name = c.getString(2)
                    val qty = c.getString(3)
                    val note = c.getString(4)
                    val s = matchScore(q, "$dom $name $note")
                    if (s > 0) {
                        results.add(GlobalSearchResult("pur_${c.getLong(0)}", "Yibe", "Shopping ($dom)", name, "Qty: $qty", "PURCHASE_LIST", purchaseDomain = dom, score = s))
                    }
                }
            }
            rdb.rawQuery("SELECT id, name, quantity FROM asbeza_items", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    val qty = c.getString(2)
                    val s = matchScore(q, "$name $qty")
                    if (s > 0) {
                        results.add(GlobalSearchResult("asb_${c.getLong(0)}", "Yibe", "Asbeza", name, qty, "ASBEZA", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 9. Recipes & Ingredients
        try {
            rdb.rawQuery("SELECT id, name, englishName, ingredientsJson, notes FROM ethiopian_recipes", null).use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1)
                    val en = c.getString(2)
                    val ing = c.getString(3)
                    val note = c.getString(4)
                    val s = matchScore(q, "$name $en $ing $note")
                    if (s > 0) {
                        results.add(GlobalSearchResult("rec_${c.getString(0)}", "Yibe", "Recipe", name, en, "RECIPES", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 10. Savings, Monthly Tracker & Daily Schedule
        try {
            rdb.rawQuery("SELECT id, description, type, dateIso, amount FROM savings_records", null).use { c ->
                while (c.moveToNext()) {
                    val desc = c.getString(1)
                    val tp = c.getString(2)
                    val dt = c.getString(3)
                    val s = matchScore(q, "$desc $tp $dt")
                    if (s > 0) {
                        results.add(GlobalSearchResult("sav_${c.getLong(0)}", "Yibe", "Savings TX", desc.ifBlank { tp }, "$dt · ${c.getDouble(4).toLong()} ብር", "SAVINGS", score = s))
                    }
                }
            }
            rdb.rawQuery("SELECT dateIso, dailyGoals, notes FROM monthly_day_records", null).use { c ->
                while (c.moveToNext()) {
                    val dt = c.getString(0)
                    val dg = c.getString(1)
                    val nt = c.getString(2)
                    val s = matchScore(q, "$dt $dg $nt")
                    if (s > 0) {
                        results.add(GlobalSearchResult("mdr_$dt", "Yibe", "Monthly Log", dt, dg.ifBlank { nt }, "MONTHLY_TRACKER", score = s))
                    }
                }
            }
            rdb.rawQuery("SELECT id, dayName, timeRange, program FROM daily_schedule_slots WHERE program != ''", null).use { c ->
                while (c.moveToNext()) {
                    val day = c.getString(1)
                    val tr = c.getString(2)
                    val prog = c.getString(3)
                    val s = matchScore(q, "$day $tr $prog")
                    if (s > 0) {
                        results.add(GlobalSearchResult("sch_${c.getLong(0)}", "Yibe", "Schedule ($day)", prog, tr, "DAILY_SCHEDULE", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 11. YouTube Record & Video Edit Projects
        try {
            rdb.rawQuery("SELECT id, title, pdfName, extractedText FROM youtube_record_projects", null).use { c ->
                while (c.moveToNext()) {
                    val title = c.getString(1)
                    val pdf = c.getString(2)
                    val ext = c.getString(3).take(500)
                    val s = matchScore(q, "$title $pdf $ext")
                    if (s > 0) {
                        results.add(GlobalSearchResult("yrec_${c.getLong(0)}", "YouTube", "Record Script", title, pdf.ifBlank { "Script project" }, "YOUTUBE_RECORD", score = s))
                    }
                }
            }
            rdb.rawQuery("SELECT id, title FROM youtube_video_projects", null).use { c ->
                while (c.moveToNext()) {
                    val title = c.getString(1)
                    val s = matchScore(q, title)
                    if (s > 0) {
                        results.add(GlobalSearchResult("yvid_${c.getLong(0)}", "YouTube", "Video Project", title, "8-Track Timeline", "YOUTUBE_VIDEO_EDIT", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        // 12. Zodiac Signs
        EthiopianCalendarUtil.ZODIAC_SIGNS.forEach { sign ->
            val s = matchScore(q, "${sign.amharicName} ${sign.id} ${sign.element}")
            if (s > 0) {
                results.add(GlobalSearchResult("zod_${sign.id}", "Yibe", "ኮከብ", "${sign.symbol} ${sign.amharicName}", sign.element, "ASTROLOGY", score = s))
            }
        }

        // 13. ID Cards (መታወቂያ)
        try {
            rdb.rawQuery("SELECT id, fullName, expiryDate, notes FROM id_cards", null).use { c ->
                while (c.moveToNext()) {
                    val fn = c.getString(1)
                    val exp = c.getString(2)
                    val nt = c.getString(3)
                    val s = matchScore(q, "$fn $exp $nt")
                    if (s > 0) {
                        results.add(GlobalSearchResult("idc_${c.getLong(0)}", "Yibe", "መታወቂያ", fn, exp.ifBlank { nt }, "ID_CARD", score = s))
                    }
                }
            }
        } catch (_: Exception) {}

        val filtered = if (categoryFilter == "ALL") {
            results
        } else {
            results.filter { it.category.equals(categoryFilter, ignoreCase = true) }
        }

        filtered.sortedByDescending { it.score }.take(limit)
    }

    /**
     * Exact substring + token prefix + typo tolerance (edit distance <= 1/2).
     */
    fun matchScore(query: String, haystack: String): Int {
        val q = query.trim().lowercase()
        val h = haystack.lowercase()
        if (q.isEmpty() || h.isEmpty()) return 0
        if (h.contains(q)) {
            return if (h.startsWith(q)) 100 else 80
        }
        val queryTokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
        if (queryTokens.isEmpty()) return 0
        val hayWords = h.split(Regex("[\\s,.;:/()_-]+")).filter { it.isNotEmpty() }

        var matchedTokens = 0
        for (qt in queryTokens) {
            var tokenMatched = false
            for (hw in hayWords) {
                if (hw.contains(qt)) {
                    tokenMatched = true
                    break
                }
                val maxDist = if (qt.length >= 5) 2 else 1
                if (abs(hw.length - qt.length) <= maxDist && levenshtein(qt, hw) <= maxDist) {
                    tokenMatched = true
                    break
                }
            }
            if (tokenMatched) matchedTokens++
        }
        return if (matchedTokens == queryTokens.size) 50 else if (matchedTokens > 0) 25 * matchedTokens else 0
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }
}
