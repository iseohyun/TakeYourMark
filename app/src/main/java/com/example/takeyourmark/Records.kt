package com.example.takeyourmark

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// --- 레코드 데이터 모델 및 저장소 ---
data class StartRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestampFormatted: String, // yyyyMMdd(E) HH:mm:ss
    val splitTimes: List<String>,   // 최대 8개 기록
    var memo: String = ""
)

class RecordRepository(context: Context) {
    private val prefs = context.getSharedPreferences("take_your_mark_db", Context.MODE_PRIVATE)

    fun getAllRecords(): List<StartRecord> {
        val jsonString = prefs.getString("records", "[]") ?: "[]"
        val list = mutableListOf<StartRecord>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val timestamp = obj.optString("timestampFormatted", "")
                val memo = obj.optString("memo", "")
                val splitsJson = obj.optJSONArray("splitTimes")
                val splits = mutableListOf<String>()
                if (splitsJson != null) {
                    for (j in 0 until splitsJson.length()) {
                        splits.add(splitsJson.getString(j))
                    }
                }
                list.add(StartRecord(id, timestamp, splits, memo))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addRecord(record: StartRecord) {
        val records = getAllRecords().toMutableList()
        records.add(0, record) // 최신 기록이 상단에 위치
        saveAll(records)
    }

    fun updateMemo(id: String, newMemo: String) {
        val records = getAllRecords().toMutableList()
        val index = records.indexOfFirst { it.id == id }
        if (index != -1) {
            records[index] = records[index].copy(memo = newMemo)
            saveAll(records)
        }
    }

    fun deleteRecord(id: String) {
        val records = getAllRecords().toMutableList()
        records.removeAll { it.id == id }
        saveAll(records)
    }

    private fun saveAll(records: List<StartRecord>) {
        val jsonArray = JSONArray()
        for (r in records) {
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("timestampFormatted", r.timestampFormatted)
            obj.put("memo", r.memo)
            val splitsArr = JSONArray()
            r.splitTimes.forEach { splitsArr.put(it) }
            obj.put("splitTimes", splitsArr)
            jsonArray.put(obj)
        }
        prefs.edit {
            putString("records", jsonArray.toString())
        }
    }
}
