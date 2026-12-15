package com.yt.App.data

data class WorkflowStepData(
    val number: Int,
    val title: String,
    val items: List<String>
)

data class OldToLeaseSectionData(
    val title: String,
    val paragraphs: List<String>,
    val bullets: List<String>
)

data class ZoningRow(val amharic: String, val english: String, val code: String)

data class ZoningCategory(
    val number: Int,
    val amharicTitle: String,
    val englishTitle: String,
    val rows: List<ZoningRow>
)

data class LeaseRow(
    val zone: String,
    val zonePrice: String,
    val category1: String,
    val leaseYear: String,
    val category2: String
)

object ServeyCanonicalData {
    const val SERVEY_ROOT_LABEL = "YT/"
    const val SERVEY_ROOT_TITLE = "የከተማ መሬት አስተዳደር አገልግሎት"
    const val SERVEY_ROOT_SUBTITLE = "የከተማ መሬት አስተዳደር፣ የይዞታ ማረጋገጫ፣ የስም ዝውውር፣ የሳይት ፕላን አሰጣጥና የሊዝ መረጃ መዝገብ"
    const val SERVEY_ROOT_GUIDANCE =
        "ይህን የሚከተለውን የሥራ መዋቅር በትክክል ጠብቀህ አደራጅ። የROOT ስም YT/ ነው። የእያንዳንዱን ክፍል ስም፣ ቅደም ተከተልና የሥራ ይዘት አትቀይር። ከዚህ በታች የተሰጡትን ጽሑፎች በትክክለኛው ክፍል አስገባ። ያልተሰጠ መረጃ አትፍጠር፤ ባዶ ክፍሎችን ባዶ አድርገህ ተዋቸው።"

    val FINAL_GUIDELINES_10 = listOf(
        "የROOT ስም YT/ እንደተሰጠው ይቆይ።",
        "ሁሉንም ክፍሎች በተሰጠው ቅደም ተከተል አስቀምጥ።",
        "የቀድሞ የተዘረዘሩትን የሥራ ፍሰቶች አትቀንስ።",
        "የይዞታ ማረጋገጫ፣ የሳይት ፕላን፣ የካርታ ህትመትና የነባር ይዞታ ወደ ሊዝ የመቀየር አግባብ በተለያዩ ክፍሎች ይቆዩ።",
        "የቤት ዝርዝር ግምት አሰራር ክፍል ባዶ ይቆይ።",
        "የሊዝ ዓመት ሰንጠረዥ ውስጥ ያልተሰጡ ዋጋዎችና ምድቦች ባዶ ይቆዩ።",
        "አዲስ ሕጋዊ መረጃ፣ ዋጋ፣ የሊዝ ዘመን፣ የካርታ ሚዛን ወይም የከተማ መመሪያ በራስህ አትፍጠር።",
        "የተቋሙ የተፈቀደ ቅጽ፣ ሲስተምና የሥራ መመሪያ ካለ ከዚያ ጋር አስማማ።",
        "የሰነዶችን ስምና የሥራ ቅደም ተከተል አትቀይር።",
        "የመጨረሻውን ውጤት በሙሉ የተደራጀ የሥራ መመሪያ መልክ አዘጋጅ።"
    )

    const val HOLDING_VERIFICATION_EXAMPLE =
        "አቤበ ከበላይሁን 200 ካሬ ሜትር የሆነ ነባር የከተማ ቦታ ገዝቷል። የስም ዝውውሩን አጠናቋል፣ አስፈላጊውን ክፍያ ከፍሏል፣ አሁን በራሱ ስም የይዞታ ማረጋገጫ እንዲሰራለት አመልክቷል።"

    val HOLDING_WORKFLOW_STEPS = listOf(
        WorkflowStepData(1, "ማመልከቻውን መቀበልና መመዝገብ", listOf(
            "የአመልካቹን ማመልከቻ መቀበል።",
            "የማመልከቻ ቁጥርና ቀን መመዝገብ።",
            "የተጠየቀው አገልግሎት የይዞታ ማረጋገጫ መሆኑን ማረጋገጥ።"
        )),
        WorkflowStepData(2, "የአመልካቹን ማንነት ማረጋገጥ", listOf(
            "የመታወቂያ ሰነድ መመርመር።",
            "በማመልከቻው ላይ የተጻፈው ስም ከመታወቂያው ጋር መጣጣሙን ማረጋገጥ።",
            "በሲስተሙ ውስጥ የተመዘገበው ስም ከሰነዱ ጋር መመሳሰሉን መፈተሽ።"
        )),
        WorkflowStepData(3, "የቀድሞ የይዞታ ማስረጃዎችን መመርመር", listOf(
            "የቀድሞ የይዞታ ማረጋገጫ።",
            "የቀድሞ ባለይዞታው ስም።",
            "የሽያጭ ውል / የስም ዝውውር ሰነድ።",
            "የሊዝ ውል ካለ።",
            "የክፍያ ደረሰኞች።",
            "የቀድሞ ካርታ።",
            "የይዞታ ቁጥር / Parcel ID / UPI።"
        )),
        WorkflowStepData(4, "የይዞታውን መዝገብ በቢሮው ሲስተም ማረጋገጥ", listOf(
            "የይዞታውን ቁጥር በሲስተሙ መፈለግ።",
            "የቀድሞ ባለይዞታው ማን እንደነበር ማረጋገጥ።",
            "የስም ዝውውሩ በሲስተሙ መጠናቀቁን ማረጋገጥ።",
            "የአቤበ ስም በመዝገቡ ላይ መመዝገቡን መፈተሽ።",
            "የይዞታው ሁኔታ ነባር ወይም ሊዝ መሆኑን ማረጋገጥ።"
        )),
        WorkflowStepData(5, "የይዞታውን ሕጋዊ ሁኔታ ማረጋገጥ", listOf(
            "የይዞታው ሕጋዊ ማስረጃ መኖሩን መፈተሽ።",
            "የይዞታው የሊዝ ውል ወይም የነባር ይዞታ ማስረጃ መመርመር።",
            "የይዞታው ላይ የተመዘገበ እገዳ፣ ክርክር፣ የሕግ ገደብ ወይም ሌላ ጉዳይ ካለ ማረጋገጥ።",
            "የሚያስፈልግ ከሆነ ጉዳዩን ለሚመለከተው ክፍል ማስተላለፍ።"
        )),
        WorkflowStepData(6, "የካዳስተር መረጃዎችን ማረጋገጥ", listOf(
            "የይዞታው ስፋት።",
            "የይዞታው ድንበር።",
            "የኮርዲኔት መረጃ።",
            "የይዞታ ቁጥር።",
            "የይዞታው አድራሻ።",
            "የመሬት አጠቃቀም።",
            "የይዞታው ስፋት በመዝገቡና በማስረጃው መካከል መመሳሰሉን ማረጋገጥ።"
        )),
        WorkflowStepData(7, "የስም ዝውውሩን ማረጋገጥ", listOf(
            "ሻጩ በቀድሞ መዝገብ ላይ ባለይዞታ መሆኑን ማረጋገጥ።",
            "ገዢውና ሻጩ የስም ዝውውር ሰነዶችን በትክክል መፈጸማቸውን መፈተሽ።",
            "የስም ዝውውሩ ክፍያ መፈጸሙን ማረጋገጥ።",
            "የስም ዝውውሩ በቢሮው ሲስተም መዘመኑን ማረጋገጥ።"
        )),
        WorkflowStepData(8, "የይዞታውን ሁኔታ በሲስተሙ ማዘመን", listOf(
            "የስም ዝውውሩ በተፈቀደው ሥርዓት መሠረት መመዝገቡን ማረጋገጥ።",
            "የባለይዞታውን ስም ወደ አቤበ ማዘመን።",
            "የይዞታውን ቁጥር በሕጋዊ ሥርዓት መሠረት መጠበቅ።",
            "የይዞታውን የቀድሞ ታሪክ አለማጥፋት።"
        )),
        WorkflowStepData(9, "የይዞታ ማረጋገጫውን ማዘጋጀት", listOf(
            "በቢሮው የተፈቀደውን ቅጽ መጠቀም።",
            "የባለይዞታውን ስም ማስገባት።",
            "የይዞታ ቁጥር ማስገባት።",
            "የይዞታውን ስፋት ማስገባት።",
            "የይዞታውን አድራሻ ማስገባት።",
            "የይዞታውን ሕጋዊ ሁኔታ በመዝገቡ መሠረት ማስገባት።",
            "የማረጋገጫውን ቁጥርና ቀን ማስገባት።"
        )),
        WorkflowStepData(10, "የማረጋገጫውን ጥራት መቆጣጠር", listOf(
            "ስም፣ የይዞታ ቁጥር፣ ስፋትና አድራሻ ትክክል መሆናቸውን ማረጋገጥ።",
            "ከዲጂታል መዝገቡ ጋር ማወዳደር።",
            "የሚያስፈልግ ማረጋገጫና ፊርማ መኖሩን ማረጋገጥ።"
        )),
        WorkflowStepData(11, "ማረጋገጫውን ለማጽደቅ ማቅረብ", listOf(
            "በተቋሙ የተፈቀደው የማጽደቅ ሥርዓት መሠረት ለሚመለከተው ኃላፊ ማቅረብ።",
            "የሚያስፈልገውን ፊርማና ማህተም ማስፈጸም።"
        )),
        WorkflowStepData(12, "ማረጋገጫውን ለአመልካቹ መስጠት", listOf(
            "የማረጋገጫውን ቁጥር መመዝገብ።",
            "ሰነዱን ለአቤበ መስጠት።",
            "የተቀበለበትን ፊርማ ወይም ደረሰኝ ማስቀመጥ።",
            "የሥራ ፋይሉን በቢሮው መዝገብ ውስጥ ማስቀመጥ።"
        ))
    )

    const val HOUSE_MAP_EXAMPLE =
        "አቤበ 200 m² የሆነ ነባር የከተማ ይዞታ ከበላይሁን ገዝቷል። የስም ዝውውሩን አጠናቋል፣ የይዞታው ማረጋገጫ በራሱ ስም ተዘጋጅቷል። አሁን በራሱ ስም የይዞታ ሳይት ፕላን / የቤት ካርታ እንዲሰራለት አመልክቷል።"

    val HOUSE_MAP_STEPS = listOf(
        WorkflowStepData(1, "ማመልከቻውን መቀበልና መመዝገብ", listOf(
            "የአመልካቹን ማመልከቻ መቀበል።",
            "የማመልከቻ ቁጥርና ቀን መመዝገብ።",
            "የተጠየቀው አገልግሎት የይዞታ ካርታ / ሳይት ፕላን መሆኑን ማረጋገጥ።"
        )),
        WorkflowStepData(2, "የሰነዶችን ሙሉነት መመርመር", listOf(
            "የአመልካቹ መታወቂያ።",
            "በአመልካቹ ስም የተዘጋጀ የይዞታ ማረጋገጫ።",
            "የስም ዝውውር ሰነድ።",
            "የሊዝ ውል ካለ።",
            "የቀድሞ የይዞታ ካርታ።",
            "የክፍያ ደረሰኝ።",
            "የይዞታ ቁጥር / Parcel ID / UPI።"
        )),
        WorkflowStepData(3, "የይዞታ ማረጋገጫውን መመርመር", listOf(
            "የባለይዞታው ስም አቤበ መሆኑን ማረጋገጥ።",
            "የይዞታ ቁጥሩን ማረጋገጥ።",
            "የይዞታውን ስፋት 200 m² መሆኑን ማረጋገጥ።",
            "የይዞታውን አድራሻና የመሬት አጠቃቀም ማረጋገጥ።",
            "የይዞታውን ነባር/ሊዝ ሁኔታ ማረጋገጥ።"
        )),
        WorkflowStepData(4, "የካዳስተር መዝገቡን ማረጋገጥ", listOf(
            "የይዞታውን ዲጂታል መዝገብ በGIS/CAD ወይም በቢሮው ሲስተም መፈለግ።",
            "የይዞታውን ድንበር ማረጋገጥ።",
            "የኮርዲኔት መረጃዎችን ማረጋገጥ።",
            "የይዞታውን ስፋት ከመዝገቡ ጋር ማወዳደር።",
            "የይዞታውን ቁጥርና የአጎራባች ይዞታዎችን መፈተሽ።"
        )),
        WorkflowStepData(5, "የይዞታውን የስም ዝውውር ማረጋገጥ", listOf(
            "የስም ዝውውሩ በሲስተሙ መጠናቀቁን ማረጋገጥ።",
            "አቤበ በመዝገቡ ላይ ባለይዞታ መሆኑን ማረጋገጥ።",
            "የይዞታው ሁኔታ በትክክል መመዝገቡን ማረጋገጥ።"
        )),
        WorkflowStepData(6, "የሳይት ፕላኑን ማዘጋጀት", listOf(
            "በGIS/CAD ወይም በቢሮው የካዳስተር ሲስተም ውስጥ የይዞታውን ካርታ ማዘጋጀት።",
            "የይዞታውን ድንበር ማሳየት።",
            "የይዞታውን ቁጥር ማስገባት።",
            "የባለይዞታውን ስም ማስገባት።",
            "የይዞታውን ስፋት ማስገባት።",
            "የይዞታውን አድራሻ ማስገባት።",
            "የመንገድና የአጎራባች ይዞታዎችን ማሳየት፣ በቢሮው ቅጽ መሠረት።",
            "የአቅጣጫ ምልክት (North Arrow) ማስገባት።",
            "የካርታ ሚዛን (Scale) ማስገባት።",
            "የመለኪያ መስመር (Scale Bar) ማስገባት።"
        )),
        WorkflowStepData(7, "የካርታውን ጥራት መቆጣጠር (Quality Control)", listOf(
            "የባለይዞታው ስም ትክክል መሆኑን ማረጋገጥ።",
            "የይዞታ ቁጥር ትክክል መሆኑን ማረጋገጥ።",
            "የይዞታው ስፋት ትክክል መሆኑን ማረጋገጥ።",
            "የይዞታው ድንበርና ኮርዲኔት ከመዝገቡ ጋር መጣጣሙን ማረጋገጥ።",
            "የካርታው ሚዛን ትክክል መሆኑን ማረጋገጥ።",
            "የካርታው አቀማመጥና ጽሑፎች በትክክል መቀመጣቸውን ማረጋገጥ።",
            "የሚያስፈልጉ የፊርማና የማረጋገጫ ክፍሎች መኖራቸውን ማረጋገጥ።"
        )),
        WorkflowStepData(8, "ካርታውን ለማጽደቅ ማቅረብ", listOf(
            "የተዘጋጀውን ካርታ ለሚመለከተው የቅየሳ/ካዳስተር ኃላፊ ማቅረብ።",
            "በተቋሙ የተፈቀደውን ማጽደቅ ሥርዓት መከተል።",
            "ካርታው ከተፈቀደ በኋላ ወደ ማተሚያ ደረጃ ማስተላለፍ።"
        )),
        WorkflowStepData(9, "የመጨረሻ የማተሚያ ፋይል ማዘጋጀት", listOf(
            "የተፈቀደውን ካርታ ወደ PDF ወይም በቢሮው የተፈቀደው የማተሚያ ፎርማት መቀየር።",
            "የካርታውን ሚዛን እንዳይቀየር ማረጋገጥ።",
            "የማተሚያ ወረቀት መጠን በቢሮው መስፈርት መሠረት ማዘጋጀት።",
            "የመጨረሻውን ፋይል በትክክለኛ ስም ማስቀመጥ።"
        )),
        WorkflowStepData(10, "ለማተሚያ ሱቅ መላክ", listOf(
            "የተፈቀደውን የመጨረሻ ፋይል ብቻ ለማተሚያ ሱቅ መስጠት።",
            "የወረቀት መጠንና የማተሚያ ሚዛን መግለጽ።",
            "የካርታው ሚዛን እንዳይቀየር መመሪያ መስጠት።",
            "“Fit to Page” ወይም በራስ-ሰር የሚቀይር አማራጭ ሚዛኑን እንዳይቀይር ማረጋገጥ።",
            "የአመልካቹን የግል መረጃ መጠበቅ።"
        )),
        WorkflowStepData(11, "ከማተሚያ ሱቅ የተመለሰውን ካርታ መፈተሽ", listOf(
            "የታተመውን ካርታ ከተፈቀደው PDF ጋር ማወዳደር።",
            "የባለይዞታውን ስም መፈተሽ።",
            "የይዞታ ቁጥርና ስፋት መፈተሽ።",
            "የይዞታውን ድንበር መፈተሽ።",
            "የካርታውን ሚዛን መፈተሽ።",
            "የጽሑፎችና የምልክቶች ጥራት መፈተሽ።",
            "ስህተት ካለ ለማስተካከያ መመለስ።"
        )),
        WorkflowStepData(12, "ካርታውን ለአመልካቹ መስጠት", listOf(
            "የካርታውን ቁጥር መመዝገብ።",
            "ካርታውን ለአቤበ መስጠት።",
            "የተቀበለበትን ፊርማ ወይም ደረሰኝ ማስቀመጥ።",
            "የሥራ ፋይሉን በቢሮው መዝገብ ውስጥ ማስቀመጥ።"
        ))
    )

    const val HOUSE_MAP_NOTE =
        "የይዞታ ማረጋገጫ፣ የይዞታ ሳይት ፕላን / ካዳስተር ካርታ እና የሕንጻ ዲዛይን ፕላን የተለያዩ ሰነዶች ናቸው። የይዞታ ሳይት ፕላን የመሬቱን ቦታ፣ ድንበርና አቀማመጥ ያሳያል፤ የሕንጻ ፕላን ግን የሕንጻውን ዲዛይንና የግንባታ አቀማመጥ ይመለከታል።"

    val HOUSE_MAP_TEXT_ITEMS = listOf(
        WorkflowStepData(1, "የተቋሙ ስም", listOf("የከተማ/ወረዳ መሬት አስተዳደር ቢሮ።")),
        WorkflowStepData(2, "የካርታው ርዕስ", listOf("የይዞታ ካርታ።", "Cadastral Parcel Map።", "Site Plan።")),
        WorkflowStepData(3, "የባለይዞታው ስም", listOf("አቤበ።")),
        WorkflowStepData(4, "የይዞታ ቁጥር", listOf("Parcel ID / UPI።")),
        WorkflowStepData(5, "የይዞታው ስፋት", listOf("200 m²፣ በመዝገቡ የተረጋገጠው ስፋት።")),
        WorkflowStepData(6, "የይዞታው አድራሻ", listOf("ክልል፣ ዞን፣ ከተማ፣ ቀበሌ/ክፍለ ከተማ።")),
        WorkflowStepData(7, "የመሬት አጠቃቀም", listOf("በመዝገቡ የተመዘገበው አጠቃቀም።")),
        WorkflowStepData(8, "የይዞታው ሁኔታ", listOf("ነባር ወይም ሊዝ፣ በተፈቀደው መዝገብ መሠረት።")),
        WorkflowStepData(9, "የካርታ ቁጥር", listOf("Map Number።")),
        WorkflowStepData(10, "የተዘጋጀበት ቀን", listOf("የካርታው የተዘጋጀበት ቀን።")),
        WorkflowStepData(11, "የካርታ ሚዛን", listOf("Scale፣ በቢሮው መስፈርት መሠረት።")),
        WorkflowStepData(12, "የአቅጣጫ ምልክት", listOf("North Arrow።")),
        WorkflowStepData(13, "የመለኪያ መስመር", listOf("Scale Bar።")),
        WorkflowStepData(14, "የምልክቶች ማብራሪያ", listOf("Legend፣ ካርታው ካስፈለገ።")),
        WorkflowStepData(15, "የማረጋገጫ ክፍል", listOf("ያዘጋጀው።", "የመረመረው።", "ያጸደቀው።", "ፊርማና ማህተም፣ በቢሮው ቅጽ መሠረት።"))
    )

    const val PRINT_SHOP_RULE =
        "የማተሚያ ቤቱ የሚከተለውን መመሪያ መከተል አለበት፦ የባለይዞታውን ስም፣ የይዞታ ቁጥር፣ ስፋት፣ ድንበር፣ ኮርዲኔት፣ የመሬት ሁኔታ ወይም ሚዛን በራሱ መገመት ወይም መቀየር የለበትም። እነዚህ ከተፈቀደው የቢሮ ፋይል መወሰድ አለባቸው።"

    val OLD_TO_LEASE_SECTIONS = listOf(
        OldToLeaseSectionData(
            title = "1. ዋናው ምክንያት፦ መሬት የግል ንብረት ሳይሆን የአጠቃቀም መብት ነው",
            paragraphs = listOf(
                "በኢትዮጵያ የከተማ መሬት በመሬት ሊዝ ሥርዓት ይተዳደራል። ሰው በከተማ መሬት ላይ የሚኖረው መብት በአጠቃላይ መሬቱን የመጠቀም ወይም የይዞታ መብት ነው። መሬቱን እንደ ተንቀሳቃሽ ንብረት በፍጹም ባለቤትነት መሸጥ አይደለም።"
            ),
            bullets = emptyList()
        ),
        OldToLeaseSectionData(
            title = "2. ነባር ይዞታ ለምን ወደ ሊዝ ይቀየራል?",
            paragraphs = listOf(
                "በአንዳንድ ከተሞች ነባር ይዞታዎች በቀድሞ ሥርዓት ተይዘው ይቆያሉ። ይህ ሥርዓት ከዘመናዊው የሊዝ ሥርዓት ጋር የተለየ ሊሆን ይችላል።",
                "ነባር ይዞታው ሲሸጥ የሚከተሉት ምክንያቶች ሊኖሩ ይችላሉ፦"
            ),
            bullets = listOf(
                "የይዞታ ሥርዓቱን ለማዘመን።",
                "የአዲሱን ባለይዞታ መብት ለመወሰን።",
                "የከተማ ፕላንን ለማስፈጸም።",
                "የመሬት ክፍያን ለመወሰን።",
                "የሊዝ ዘመንና ግዴታዎችን በሕግ ለመግለጽ።"
            )
        ),
        OldToLeaseSectionData(
            title = "3. ሽያጭ ሲፈጸም በተግባር ምን ይከሰታል?",
            paragraphs = listOf("ምሳሌ፦"),
            bullets = listOf(
                "ቀድሞ ባለይዞታው በነባር ሥርዓት የተያዘ 200 m² ይዞታ አለው።",
                "ይዞታው በሽያጭ ሲተላለፍ የቢሮው ምርመራ ይደረጋል።",
                "የቀድሞ ማስረጃ፣ የይዞታ ሁኔታ፣ የከተማ ፕላን፣ የሊዝ ሕግና የአካባቢው ደንብ ይመረመራሉ።",
                "በሚመለከተው ሕግ መሠረት የሊዝ ይዞታ ምዝገባና ውል ሊደረግ ይችላል።"
            )
        ),
        OldToLeaseSectionData(
            title = "4. ሁሉም ነባር ይዞታ ሲሸጥ ወደ ሊዝ ይቀየራል?",
            paragraphs = listOf(
                "ሁሉም ነባር ይዞታ በሽያጭ ብቻ ወደ ሊዝ ይቀየራል ብሎ በአጠቃላይ መወሰን አይቻልም።",
                "ይህ በሚከተሉት ላይ ይመሰረታል፦"
            ),
            bullets = listOf(
                "የከተማው የሊዝ ደንብና መመሪያ።",
                "የይዞታው ቀድሞ ሕጋዊ ሁኔታ።",
                "የይዞታው ምዝገባና የማስረጃ አይነት።",
                "የከተማው ፕላን።",
                "የሽያጭ ወይም የውርስ ዝውውር መሆኑ።"
            )
        ),
        OldToLeaseSectionData(
            title = "5. በስም ዝውውር ሥራ ላይ የሚደረግ ማረጋገጫ",
            paragraphs = emptyList(),
            bullets = listOf(
                "1. ይዞታው በምን ዓይነት የቀድሞ ማስረጃ እንደተያዘ መመርመር።",
                "2. በከተማው የሚተገበረውን የሊዝ ደንብ ወይም መመሪያ መመልከት።",
                "3. ሽያጩ ወደ ሊዝ ለመቀየር የሚያስገድድ ሕጋዊ ሁኔታ መሆኑን ማረጋገጥ።",
                "4. የሊዝ ዘመን፣ ክፍያ፣ የመሬት አጠቃቀምና የይዞታ መብት በሚመለከተው አካል እንዲወሰን ማድረግ።",
                "5. በሲስተሙ የይዞታውን ሁኔታ በትክክል ማስተካከል።",
                "6. የቀድሞውን መዝገብና የዝውውር ታሪክ አለማጥፋት።"
            )
        )
    )

    const val OLD_TO_LEASE_PRINCIPLE =
        "የሥራ መርህ፦ ነባር ይዞታ ሲሸጥ ወደ ሊዝ መቀየሩ የሚፈጸመው በሕግና በከተማው የተፈቀደ ሥርዓት መሠረት ነው። የስም ዝውውር ባለሙያው በራሱ የሚወስነው ጉዳይ አይደለም።"

    const val SITE_PLAN_INTRO_TITLE = "1. የይዞታ ማረጋገጫውን መመርመር"
    const val SITE_PLAN_INTRO_TEXT =
        "የይዞታ ሳይት ፕላን እንዲሰራለት ማመልከቻ ሲቀርብ፣ መጀመሪያ የይዞታ ማረጋገጫውን ወይም በቢሮው የሚገኘውን የይዞታ መዝገብ ይመለከቱ።"
    const val SITE_PLAN_1_1_TITLE = "1.1 የይዞታ ማረጋገጫ የምርመራ ዝርዝር"
    val SITE_PLAN_1_1 = listOf(
        "የባለይዞታው ሙሉ ስም — አቤበ መሆኑን።",
        "የይዞታ ቁጥር / Parcel ID / UPI።",
        "የይዞታው ስፋት — 200 m² መሆኑን።",
        "የይዞታው አድራሻ — ከተማ፣ ቀበሌ፣ ክፍለ ከተማ።",
        "የመሬት አጠቃቀም — በመዝገቡ የተመዘገበው።",
        "የይዞታው የመሬት ሁኔታ — ነባር ወይም ሊዝ።",
        "የሊዝ ውል ቁጥርና የሊዝ ዘመን — ካለ።",
        "የይዞታው ድንበርና ኮርዲኔት መረጃ።",
        "የስም ዝውውሩ በሲስተሙ መጠናቀቁን።"
    )
    const val SITE_PLAN_1_2_TITLE = "1.2 የይዞታውን ሁኔታ ማረጋገጥ"
    const val SITE_PLAN_1_2_INTRO =
        "አቤበ ይዞታውን ከበላይሁን ገዝቷል ብለን ብቻ የይዞታውን ሁኔታ አንቀይርም። በቢሮው መዝገብ ላይ የሚታየውን ሕጋዊ ሁኔታ እንመለከታለን።"
    val SITE_PLAN_1_2_ITEMS = listOf(
        "ነባር ይዞታ በአቤበ ስም ተመዝግቧል፦ በነባር ሁኔታው መሠረት ሳይት ፕላን ያዘጋጃሉ።",
        "ወደ ሊዝ ተቀይሯል፦ የሊዝ ውልና የተመዘገበውን የሊዝ ሁኔታ በሳይት ፕላኑ ላይ ያሳያሉ።",
        "የስም ዝውውሩ ተፈጽሟል ነገር ግን በሲስተሙ አልተዘመነም፦ ከሳይት ፕላን ማዘጋጀት በፊት የመዝገቡን ማስተካከያ ያስፈጽማሉ።",
        "የይዞታ ሁኔታው አልተረጋገጠም፦ ለሚመለከተው የመሬት አስተዳደር/ሊዝ ክፍል ያስተላልፋሉ።"
    )
    const val SITE_PLAN_1_3_TITLE = "1.3 የሳይት ፕላኑን ማዘጋጀት"
    const val SITE_PLAN_1_3_INTRO =
        "የይዞታው መረጃ ከተረጋገጠ በኋላ በGIS፣ CAD ወይም በቢሮው የካዳስተር ሲስተም ውስጥ የሳይት ፕላኑን ያዘጋጃሉ። በሳይት ፕላኑ ላይ በቢሮው የተፈቀደው ቅጽ መሠረት የሚከተሉት ይታያሉ፦"
    val SITE_PLAN_1_3_ITEMS = listOf(
        "የይዞታው ድንበር።",
        "የይዞታ ቁጥር።",
        "የባለይዞታው ስም — አቤበ።",
        "የይዞታው ስፋት — 200 m²።",
        "የይዞታው አድራሻ።",
        "የአጎራባች ይዞታዎች ቁጥር፣ ካርታው ካሳየ።",
        "የመንገድ አቀማመጥ።",
        "የአቅጣጫ ምልክት (North Arrow)።",
        "የካርታ ሚዛን (Scale)።",
        "የመለኪያ መስመር (Scale Bar)።",
        "የኮርዲኔት ወይም የድንበር መረጃ፣ በተቋሙ መስፈርት መሠረት።"
    )
    const val SITE_PLAN_1_4_TITLE = "1.4 የሳይት ፕላኑን ማረጋገጥ"
    const val SITE_PLAN_1_4_INTRO = "ካርታውን ከማተሚያ ቤት በፊት የሚከተሉትን ይፈትሹ፦"
    val SITE_PLAN_1_4_ITEMS = listOf(
        "1. የባለይዞታው ስም ከማረጋገጫው ጋር ተመሳሳይ ነው?",
        "2. የይዞታ ቁጥሩ ትክክል ነው?",
        "3. ስፋቱ 200 m² ነው?",
        "4. የይዞታው ድንበር ከዲጂታል ካዳስተር መዝገቡ ጋር ይጣጣማል?",
        "5. የመንገድና የአጎራባች ይዞታዎች አቀማመጥ ትክክል ነው?",
        "6. የሊዝ/ነባር ይዞታ ሁኔታው በተቋሙ የተፈቀደው መሠረት ተገልጿል?",
        "7. የካርታው ሚዛንና የማተሚያ መጠኑ ትክክል ነው?"
    )
    const val SITE_PLAN_1_5_TITLE = "1.5 ለማተሚያ ቤቱ መላክ"
    val SITE_PLAN_1_5_ITEMS = listOf(
        "ካርታው ከተመረመረና ከተፈቀደ በኋላ የመጨረሻውን PDF ወይም የማተሚያ ፋይል ይሰጣሉ።",
        "የማተሚያ ወረቀት መጠንና ሚዛን ይገልጻሉ።",
        "ማተሚያ ቤቱ የይዞታ ስም፣ ቁጥር፣ ስፋትና ድንበር እንዳይቀይር ያሳስባሉ።",
        "ከታተመ በኋላ ከዲጂታል ፋይሉ ጋር ያወዳድራሉ።"
    )

    val initialBanks = listOf(
        "ኢባንክ", "Commercial Bank of Ethiopia", "Awash Bank", "Dashen Bank",
        "Bank of Abyssinia", "Wegagen Bank", "Nib International Bank", "Hibret Bank",
        "Oromia Bank", "Cooperative Bank of Oromia", "Bunna Bank", "Zemen Bank",
        "Berhan Bank", "Enat Bank", "Lion International Bank", "Addis International Bank",
        "Amhara Bank", "Tsedey Bank", "Siinqee Bank", "Goh Betoch Bank",
        "ZamZam Bank", "Hijra Bank", "Ahadu Bank", "Tsehay Bank"
    )

    val socialPlatforms = listOf(
        "TikTok", "Facebook", "YouTube", "Instagram",
        "Telegram", "X / Twitter", "Snapchat", "Other"
    )

    val initialAsbeza = listOf(
        "ምስር" to "1 ኪሎ",
        "ስኳር" to "",
        "መኮረኒ" to "",
        "ፓስታ" to "",
        "እንቁላል" to "",
        "ቲማቲም" to "",
        "ሽንኩርት" to "",
        "ቃርያ" to "",
        "ሎሚ" to "",
        "በሶ" to "",
        "የለዉዝ ቅቤ" to "",
        "አቮካዶ" to "",
        "ሻይ ቅጠል" to "",
        "የሻይ ቅመም" to ""
    )

    val daysOfWeek = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    )

    val exactTimeRanges = listOf(
        "12:30–1:30 AM",
        "1:30–2:30 AM",
        "2:30–6:00 AM",
        "6:00–7:30 AM",
        "7:30–10:00 AM",
        "10:00–11:00 PM",
        "11:00–12:30 PM",
        "12:30–1:00 PM",
        "1:00–2:00 PM",
        "2:00–2:30 PM"
    )

    val leaseTable = listOf(
        LeaseRow("መስኖ በር", "", "መኖሪያ", "99", ""),
        LeaseRow("ላይ ቦሌ", "", "ንግድ", "75", ""),
        LeaseRow("ታች ቦሌ", "", "", "", "")
    )

    val holdingSteps = listOf(
        "1. ማመልከቻውን መቀበልና መመዝገብ",
        "2. የአመልካቹን ማንነት ማረጋገጥ",
        "3. የቀድሞ የይዞታ ማስረጃዎችን መመርመር",
        "4. የይዞታውን መዝገብ በቢሮው ሲስተም ማረጋገጥ",
        "5. የይዞታውን ሕጋዊ ሁኔታ ማረጋገጥ",
        "6. የካዳስተር መረጃዎችን ማረጋገጥ",
        "7. የስም ዝውውሩን ማረጋገጥ",
        "8. የይዞታውን ሁኔታ በሲስተሙ ማዘመን",
        "9. የይዞታ ማረጋገጫውን ማዘጋጀት",
        "10. የማረጋገጫውን ጥራት መቆጣጠር",
        "11. ማረጋገጫውን ለማጽደቅ ማቅረብ",
        "12. ማረጋገጫውን ለአመልካቹ መስጠት"
    )

    val zoningCategories = listOf(
        ZoningCategory(1, "መኖሪያ", "RESIDENTIAL", listOf(
            ZoningRow("መኖሪያ", "Residential", "R"),
            ZoningRow("ነባር መኖሪያ", "Existing Residential", "R1"),
            ZoningRow("ንጹህ ነባር መኖሪያ (?)", "Pure Existing Residential (?)", "R11"),
            ZoningRow("የታቀደ መኖሪያ", "Proposed Residential", "R2"),
            ZoningRow("ንጹህ የታቀደ መኖሪያ (?)", "Pure Proposed Residential (?)", "R21"),
            ZoningRow("የተቀላቀለ የታቀደ መኖሪያ (?)", "Mixed Proposed Residential (?)", "R22")
        )),
        ZoningCategory(2, "አገልግሎት", "SERVICES", listOf(
            ZoningRow("አገልግሎት", "Services", "S"),
            ZoningRow("ትምህርት", "Education", "S1"),
            ZoningRow("መዋዕለ ሕፃናት", "K.G.", "S11"),
            ZoningRow("የመጀመሪያ ደረጃ ትምህርት ቤት", "Primary School", "S12 (?)"),
            ZoningRow("የሁለተኛ ደረጃ ትምህርት ቤት", "Secondary School", "S13 (?)"),
            ZoningRow("ቴሌቪዥን (?)", "TV (?)", "S16 (?)"),
            ZoningRow("ጤና", "Health", "S2"),
            ZoningRow("የጤና ጣቢያ", "Health Center", "S21 (?)"),
            ZoningRow("ደረጃ አንድ ሆስፒታል", "Level One Hospital", "S22 (?)"),
            ZoningRow("የእንስሳት ክሊኒክ", "Animal Clinic", "S23 (?)"),
            ZoningRow("ሲቪክ፣ ባህላዊና ማህበራዊ ድጋፍ", "Civic, Cultural & Social Welfare", "S3"),
            ZoningRow("ባለብዙ ዓላማ አዳራሽ", "Multipurpose Hall", "S34 (?)"),
            ZoningRow("ቤተ-መጻሕፍት", "Library", "S35 (?)"),
            ZoningRow("ሃይማኖት", "Religion", "S4"),
            ZoningRow("የኦርቶዶክስ ቤተ-ክርስቲያን", "Orthodox Church", "S41"),
            ZoningRow("የፕሮቴስታንት ቤተ-ክርስቲያን", "Protestant Church", "S42"),
            ZoningRow("የካቶሊክ ቤተ-ክርስቲያን (?)", "Catholic Church (?)", "S?"),
            ZoningRow("የውሃ ማጠራቀሚያ", "Water Reservoir", "S?"),
            ZoningRow("የሜትሮሎጂ ጣቢያ", "Metrology Station", "S?"),
            ZoningRow("ቴሌኮሙኒኬሽን", "Telecommunication", "S?"),
            ZoningRow("የቆሻሻ ማስወገጃና መጣያ ቦታ", "Waste Disposal and Landfill Sites", "S?"),
            ZoningRow("የማዘጋጃ ቤት መቃብር", "Municipal Cemetery", "S?"),
            ZoningRow("የአጭር ጊዜ ሥልጠና ማዕከል", "Short Term Training Center (FTC)", "S?")
        )),
        ZoningCategory(3, "ንግድ", "COMMERCE", listOf(
            ZoningRow("ንግድ", "Commerce", "CO"),
            ZoningRow("ሆቴል፣ ማንኛውም ንግድ እና የንግድ ማዕከል (?)", "Hotel, Commercial and Shopping Center (?)", "CO1"),
            ZoningRow("ሳምንታዊ / አጠቃላይ ክፍት ገበያ", "Weekly / General Open Market", "CO21"),
            ZoningRow("ዕለታዊ ገበያ / ጉልት", "Daily Market / Gult", "CO22"),
            ZoningRow("የእንስሳት ገበያ", "Livestock Market", "CO23"),
            ZoningRow("የሥራ ማስኬጃና አነስተኛ ምርት ገበያ (?)", "Workshop & Small Scale Products Market (?)", "CO?")
        )),
        ZoningCategory(4, "አስተዳደር", "ADMINISTRATION", listOf(
            ZoningRow("አስተዳደር", "Administration", "AD"),
            ZoningRow("የመንግሥት ቢሮ", "Government Office", "AD1"),
            ZoningRow("የክልል / የአካባቢ ቢሮ (?)", "Regional / Local Office (?)", "AD11 (?)"),
            ZoningRow("የከተማ አስተዳደር ቢሮ", "Municipal / Urban Administration Office", "AD12 (?)"),
            ZoningRow("የማህበረሰብ ፖሊስ", "Community Policing", "AD15"),
            ZoningRow("የከተማ ማዘጋጃ ቤት", "Town Municipality", "AD18 (?)")
        )),
        ZoningCategory(5, "ማምረቻና ማከማቻ", "MANUFACTURING & STORAGE", listOf(
            ZoningRow("ማምረቻና ማከማቻ", "Manufacturing & Storage", "M"),
            ZoningRow("ትልቅና መካከለኛ ደረጃ ብክለት የሚያስከትል ኢንዱስትሪ", "Large and Medium Scale Pollutant Industry", "M11"),
            ZoningRow("የእንጨትና የብረት ሥራ", "Wood & Metal Work", "M131"),
            ZoningRow("ብክለት የማያስከትል የኢንዱስትሪ ምርት መጋዘን", "Non-Pollutant Industrial Product Warehouse", "M2 (?)")
        )),
        ZoningCategory(6, "ትራንስፖርት", "TRANSPORTATION", listOf(
            ZoningRow("ትራንስፖርት", "Transportation", "T"),
            ZoningRow("የመኪና ማቆሚያ / ፓርኪንግ (?)", "Parking (?)", "T1"),
            ZoningRow("የመኪና ማቆሚያ", "Car Parking", "T2"),
            ZoningRow("የጭነት ተርሚናል", "Freight Terminal", "T4")
        )),
        ZoningCategory(7, "መዝናኛ", "RECREATION", listOf(
            ZoningRow("መዝናኛ", "Recreation", "RE"),
            ZoningRow("የመጫወቻ ቦታ", "Play Lot / Play Space", "RE11"),
            ZoningRow("የሰፈር መጫወቻ ቦታ", "Neighborhood Playground", "RE12"),
            ZoningRow("የወጣቶች ማዕከል", "Youth Center", "RE13 (?)"),
            ZoningRow("የሥራ ደረጃ የስፖርት ሜዳ (?)", "Work Level Sport Field (?)", "RE15 (?)"),
            ZoningRow("ፓርክና የአትክልት ቦታ", "Park and Garden", "RE?")
        )),
        ZoningCategory(8, "ደን", "FOREST", listOf(
            ZoningRow("ደን", "Forest", "F"),
            ZoningRow("መከላከያ ዞን", "Buffer Zone", "F1"),
            ZoningRow("የተራራ አረንጓዴ ማዕቀፍ", "Mountain Green Frame", "F4")
        )),
        ZoningCategory(9, "የከተማ ግብርና", "URBAN AGRICULTURE", listOf(
            ZoningRow("የከተማ ግብርና", "Urban Agriculture", "A"),
            ZoningRow("የእንስሳት እርባታ", "Animal Husbandry", "A1"),
            ZoningRow("የአትክልት ልማት", "Horticulture", "A2")
        )),
        ZoningCategory(10, "ልዩ ተግባር", "SPECIAL FUNCTION", listOf(
            ZoningRow("ልዩ ተግባር", "Special Function", "SF"),
            ZoningRow("ገደል፣ ጉሊና የወንዝ መስመር", "Gorge, Gully, Stream Line", "SF2"),
            ZoningRow("የቆሻሻ መጣያ ቦታ (?)", "Dumping Area (?)", "SF?"),
            ZoningRow("የእርድ ቤት", "Slaughter House", "ST1")
        ))
    )
}
