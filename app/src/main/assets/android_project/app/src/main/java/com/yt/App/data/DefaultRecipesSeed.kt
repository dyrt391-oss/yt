package com.yt.App.data

import org.json.JSONArray
import org.json.JSONObject

object DefaultRecipesSeed {
    private fun ingJson(list: List<Triple<String, Double, String>>): String {
        val arr = JSONArray()
        list.forEach { (name, qty, unit) ->
            arr.put(JSONObject().put("name", name).put("qty", qty).put("unit", unit))
        }
        return arr.toString()
    }

    private fun stepsJson(list: List<Pair<String, Int>>): String {
        val arr = JSONArray()
        list.forEach { (text, sec) ->
            arr.put(JSONObject().put("instruction", text).put("timerSeconds", sec))
        }
        return arr.toString()
    }

    val recipes: List<RecipeEntity> = listOf(
        RecipeEntity(
            id = "rec_misir_wot",
            name = "ምስር ወጥ (Misir Wot)",
            englishName = "Spiced Red Lentil Stew",
            servings = 4,
            prepMinutes = 15,
            cookMinutes = 35,
            ingredientsJson = ingJson(
                listOf(
                    Triple("ቀይ ምስር (Red lentils)", 250.0, "g"),
                    Triple("ቀይ ሽንኩርት (Red onions)", 2.0, "pcs"),
                    Triple("በርበሬ (Berbere spice)", 2.0, "tbsp"),
                    Triple("ነጭ ሽንኩርት (Garlic)", 3.0, "cloves"),
                    Triple("ዝንጅብል (Ginger)", 1.0, "tsp"),
                    Triple("ዘይት ወይም ንጥር ቅቤ (Oil/Niter Kibbeh)", 3.0, "tbsp"),
                    Triple("ጨው (Salt)", 1.0, "tsp"),
                    Triple("ውሃ (Water)", 750.0, "ml")
                )
            ),
            stepsJson = stepsJson(
                listOf(
                    "ቀይ ሽንኩርቱን በደቃቁ ከትፎ ያለዘይት በዝቅተኛ እሳት ለ10 ደቂቃ ማብሰል።" to 600,
                    "ዘይቱን ጨምሮ ለ5 ደቂቃ በደንብ ማቁላላት።" to 300,
                    "በርበሬን ጨምሮ ከትንሽ ሞቅ ያለ ውሃ ጋር ለ5 ደቂቃ ማብሰል።" to 300,
                    "ነጭ ሽንኩርት እና ዝንጅብል ጨምሮ ለ2 ደቂቃ ማማሰል።" to 120,
                    "የታጠበውን ምስር እና የፈላ ውሃ ጨምሮ ማንተክተክ።" to 900,
                    "በዝቅተኛ እሳት ምስሩ እስኪበስል ማብሰል።" to 480,
                    "ጨውን ማስተካከል እና ለ3 ደቂቃ ማቆየት።" to 180,
                    "ከእንጀራ ጋር በሞቁ ማቅረብ።" to 0
                )
            ),
            favorite = true,
            notes = "",
            rating = 5
        )
    ) + listOf(
        "rec_doro_wot" to ("ዶሮ ወጥ (Doro Wot)" to "Ethiopian Chicken Stew"),
        "rec_shiro" to ("ሽሮ ወጥ (Shiro Wot)" to "Roasted Chickpea Stew"),
        "rec_tibs" to ("ጥብስ (Beef Tibs)" to "Sauteed Spiced Beef"),
        "rec_kitfo" to ("ክትፎ (Kitfo)" to "Minced Beef with Mitmita & Kibbeh"),
        "rec_key_wot" to ("ቀይ ወጥ (Key Wot)" to "Spiced Red Beef Stew"),
        "rec_alicha_wot" to ("አልጫ ወጥ (Alicha Beef)" to "Mild Turmeric Beef Stew"),
        "rec_kik_alicha" to ("ክክ አልጫ (Kik Alicha)" to "Yellow Split Pea Stew"),
        "rec_gomen" to ("ጎመን (Gomen)" to "Spiced Collard Greens"),
        "rec_atkilt" to ("አትክልት ወጥ (Atkilt Wot)" to "Cabbage, Potato & Carrot Stew"),
        "rec_timatim" to ("ቲማቲም ስልስ (Timatim Silse)" to "Fresh Tomato Onion Relish"),
        "rec_azifa" to ("አዚፋ (Azifa)" to "Green Lentil Mustard Salad"),
        "rec_beyaynetu" to ("በያይነቱ (Beyaynetu)" to "Fasting Mixed Platter"),
        "rec_injera" to ("እንጀራ (Teff Injera)" to "Fermented Teff Flatbread"),
        "rec_chechebsa" to ("ጨጨብሳ (Chechebsa)" to "Crispy Flatbread with Kibbeh & Berbere"),
        "rec_genfo" to ("ገንፎ (Genfo)" to "Barley Breakfast Porridge"),
        "rec_firfir" to ("ፍርፍር (Quanta Firfir)" to "Spiced Injera Strip Stew"),
        "rec_ful" to ("ፉል (Ful Medames)" to "Spiced Fava Beans Breakfast"),
        "rec_kinche" to ("ቅንጬ (Kinche)" to "Cracked Wheat Breakfast"),
        "rec_besso" to ("በሶ (Besso Shake/Chibito)" to "Roasted Barley Flour Energy Drink"),
        "rec_dulet" to ("ዱለት (Dulet)" to "Spiced Tripe, Liver & Lean Beef"),
        "rec_bozena_shiro" to ("ቦዘና ሽሮ (Bozena Shiro)" to "Diced Meat Chickpea Stew"),
        "rec_gomen_besiga" to ("ጎመን በስጋ (Gomen Besiga)" to "Collard Greens with Beef"),
        "rec_tihlo" to ("ጥህሎ (Tihlo)" to "Tigrayan Barley Dough Balls"),
        "rec_derek_tibs" to ("ደረቅ ጥብስ (Derek Tibs)" to "Crisp Pan-Roasted Beef"),
        "rec_minchet" to ("ምንቸት አብሽ (Minchet Abish)" to "Spiced Ground Beef Stew"),
        "rec_duba_wot" to ("ዱባ ወጥ (Duba Wot)" to "Ethiopian Pumpkin Stew"),
        "rec_fosolia" to ("ፎሶሊያ (Fosolia)" to "Sauteed Green Beans & Carrots"),
        "rec_buna" to ("የቡና ስነ-ስርዓት (Buna)" to "Traditional Coffee Ceremony"),
        "rec_tej" to ("ጠጅ (Tej Honey Wine)" to "Ethiopian Honey Wine"),
        "rec_amicho" to ("ቆጮ እና ክትፎ (Kocho)" to "False Banana Bread Pairing"),
        "rec_pasta_esrael" to ("ማካሮኒ በስልስ (Pasta Silse)" to "Ethiopian Spiced Tomato Pasta"),
        "rec_asa_gulash" to ("አሳ ጉላሽ (Asa Gulash)" to "Spiced Lake Fish Stew"),
        "rec_chiko" to ("ጭኮ (Chiko)" to "Spiced Barley Flour Travel Bar")
    ).map { (id, pair) ->
        RecipeEntity(
            id = id,
            name = pair.first,
            englishName = pair.second,
            servings = 4,
            prepMinutes = 15,
            cookMinutes = 30,
            ingredientsJson = ingJson(
                listOf(
                    Triple("ቀይ ሽንኩርት (Onion)", 2.0, "pcs"),
                    Triple("ነጭ ሽንኩርት (Garlic)", 3.0, "cloves"),
                    Triple("ዘይት / ቅቤ (Oil/Kibbeh)", 2.0, "tbsp"),
                    Triple("ጨው እና ቅመማ ቅመም (Salt & Spice)", 1.0, "tsp")
                )
            ),
            stepsJson = stepsJson(
                listOf(
                    "ንጥረ ነገሮቹን አጥቦና ከትፎ ማዘጋጀት።" to 300,
                    "በመካከለኛ እሳት ሽንኩርቱን እና ቅመሙን ማብሰል።" to 600,
                    "በደንብ ተዋህዶ ሲበስል በሞቁ ማቅረብ።" to 0
                )
            ),
            favorite = false,
            notes = "",
            rating = 4
        )
    }
}
