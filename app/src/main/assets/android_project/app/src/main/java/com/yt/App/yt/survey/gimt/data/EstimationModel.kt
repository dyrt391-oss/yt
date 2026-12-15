package com.yt.App.yt.survey.gimt.data

import com.yt.App.data.SurveyEstimationEntity
import com.yt.App.data.YtDao
import com.yt.App.util.EthiopianCalendarUtil
import com.yt.App.yt.survey.gimt.calculation.EstimationCalculator
import com.yt.App.yt.survey.gimt.calculation.EstimationMode
import com.yt.App.yt.survey.gimt.calculation.EstimationWorkItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class EstimationRecord(
    val id: Long = 0L,
    val uid: String = UUID.randomUUID().toString(),
    val ownerName: String = "",
    val address: String = "",
    val houseType: String = "",
    val landAreaSqM: String = "",
    val builtAreaSqM: String = "",
    val valuatorName: String = "",
    val documentNumber: String = "",
    val estimateDate: String = EthiopianCalendarUtil.todayIso(),
    val sectionA: List<EstimationWorkItem> = defaultSectionAItems(),
    val sectionB: List<EstimationWorkItem> = defaultSectionBItems(),
    val mode: EstimationMode = EstimationMode.AUTO,
    val manualTotalInput: String = "",
    val percentageText: String = "5",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toPayloadJson(): String {
        val root = JSONObject()
        root.put("uid", uid)
        root.put("landAreaSqM", landAreaSqM)
        root.put("builtAreaSqM", builtAreaSqM)
        root.put("mode", mode.name)
        root.put("manualTotalInput", manualTotalInput)
        root.put("percentageText", percentageText)

        fun encodeItems(list: List<EstimationWorkItem>): JSONArray {
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("code", item.code)
                        put("title", item.title)
                        put("orig", item.originalAmount)
                        put("disp", item.displayAmount)
                    }
                )
            }
            return arr
        }

        root.put("sectionA", encodeItems(sectionA))
        root.put("sectionB", encodeItems(sectionB))
        return root.toString()
    }

    fun toEntity(): SurveyEstimationEntity {
        val computed = EstimationCalculator.computeEstimation(
            sectionA = sectionA,
            sectionB = sectionB,
            mode = mode,
            manualTotalInput = manualTotalInput,
            percentageText = percentageText
        )
        return SurveyEstimationEntity(
            id = id,
            ownerName = ownerName.trim(),
            address = address.trim(),
            houseType = houseType.trim(),
            documentNumber = documentNumber.trim(),
            valuatorName = valuatorName.trim(),
            estimateDate = estimateDate.ifBlank { EthiopianCalendarUtil.todayIso() },
            mode = mode.name,
            sectionATotal = computed.sectionATotal.toDouble(),
            sectionBTotal = computed.sectionBTotal.toDouble(),
            totalSum = computed.totalSum.toDouble(),
            landValuePct = computed.percentageValue.toDouble(),
            finalResult = computed.finalResult.toDouble(),
            amharicWords = computed.finalResultAmharicWords,
            payloadJson = toPayloadJson(),
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis()
        )
    }

    companion object {
        val SECTION_A_DEFAULTS = listOf(
            "ሀ/ 1" to "የቁፋሮ የአፈር ስራ",
            "ሀ/ 2" to "የአርማታ ኮንትራት ስራ",
            "ሀ/ 3" to "የድንጋይ ግንብ ስራ"
        )

        val SECTION_B_DEFAULTS = listOf(
            "ለ/ 1" to "የአርማታ / ኮንክሪት / ስራ",
            "ለ/ 2" to "የግድግዳ ስራ",
            "ለ/ 3" to "የጣራ ስራ",
            "ለ/ 4" to "የአናጢ ስራ",
            "ለ/ 5" to "የበርና መስኮት ስራ",
            "ለ/ 6" to "የቀለም ቅብ ስራ",
            "ለ/ 7" to "የማጠናቀቂያ ስራ",
            "ለ/ 8" to "የኤሌትሪክ ስራ",
            "ለ/ 9" to "የሴፕቲክ ታንክ ስራ"
        )

        fun defaultSectionAItems(): List<EstimationWorkItem> =
            SECTION_A_DEFAULTS.mapIndexed { idx, (code, title) ->
                EstimationWorkItem(id = "a_${idx + 1}", code = code, title = title)
            }

        fun defaultSectionBItems(): List<EstimationWorkItem> =
            SECTION_B_DEFAULTS.mapIndexed { idx, (code, title) ->
                EstimationWorkItem(id = "b_${idx + 1}", code = code, title = title)
            }

        fun createBlank(): EstimationRecord {
            val now = System.currentTimeMillis()
            val seq = now.toString().takeLast(5)
            return EstimationRecord(
                documentNumber = "EST-${EthiopianCalendarUtil.todayIso().take(4)}-$seq",
                estimateDate = EthiopianCalendarUtil.todayIso(),
                createdAt = now,
                updatedAt = now
            )
        }

        fun fromEntity(entity: SurveyEstimationEntity): EstimationRecord {
            val defA = defaultSectionAItems()
            val defB = defaultSectionBItems()
            return runCatching {
                val obj = JSONObject(entity.payloadJson)
                fun decodeItems(key: String, defaults: List<EstimationWorkItem>): List<EstimationWorkItem> {
                    val arr = obj.optJSONArray(key) ?: return defaults
                    return defaults.mapIndexed { idx, def ->
                        val jo = arr.optJSONObject(idx) ?: return@mapIndexed def
                        EstimationWorkItem(
                            id = jo.optString("id", def.id).ifBlank { def.id },
                            code = def.code,
                            title = jo.optString("title", def.title).ifBlank { def.title },
                            originalAmount = jo.optString("orig", ""),
                            displayAmount = jo.optString("disp", "")
                        )
                    }
                }
                val parsedMode = if (obj.optString("mode") == EstimationMode.MANUAL.name ||
                    entity.mode == EstimationMode.MANUAL.name
                ) EstimationMode.MANUAL else EstimationMode.AUTO
                EstimationRecord(
                    id = entity.id,
                    uid = obj.optString("uid", UUID.randomUUID().toString()),
                    ownerName = entity.ownerName,
                    address = entity.address,
                    houseType = entity.houseType,
                    landAreaSqM = obj.optString("landAreaSqM", ""),
                    builtAreaSqM = obj.optString("builtAreaSqM", ""),
                    valuatorName = entity.valuatorName,
                    documentNumber = entity.documentNumber,
                    estimateDate = entity.estimateDate.ifBlank { EthiopianCalendarUtil.todayIso() },
                    sectionA = decodeItems("sectionA", defA),
                    sectionB = decodeItems("sectionB", defB),
                    mode = parsedMode,
                    manualTotalInput = obj.optString("manualTotalInput", ""),
                    percentageText = obj.optString("percentageText", "5").ifBlank { "5" },
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }.getOrElse {
                EstimationRecord(
                    id = entity.id,
                    ownerName = entity.ownerName,
                    address = entity.address,
                    houseType = entity.houseType,
                    valuatorName = entity.valuatorName,
                    documentNumber = entity.documentNumber,
                    estimateDate = entity.estimateDate,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }
        }
    }
}

class EstimationRepository(private val dao: YtDao) {
    fun observeAll(): Flow<List<EstimationRecord>> =
        dao.observeSurveyEstimations().map { rows -> rows.map(EstimationRecord::fromEntity) }

    suspend fun save(record: EstimationRecord): Long =
        dao.upsertSurveyEstimation(record.toEntity())

    suspend fun delete(record: EstimationRecord) {
        if (record.id > 0L) {
            dao.deleteSurveyEstimation(record.toEntity())
        }
    }
}
