package com.filemanager.utils

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object FolderHistoryManager {
    private const val PREF_NAME = "fm_folder_history"
    private const val KEY_VISITS = "folder_visit_counts"
    private const val KEY_RECENT = "folder_recent_visits"
    private const val MAX_RECENT_STORED = 50

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Ghi nhận 1 lần người dùng truy cập vào thư mục folderPath
     * (cập nhật cả số lượt truy cập và danh sách truy cập gần đây).
     */
    fun recordFolderVisit(context: Context, folderPath: String) {
        if (folderPath.isBlank()) return
        val file = File(folderPath)
        if (!file.exists() || !file.isDirectory) return

        try {
            val prefs = getPrefs(context)

            // 1. Cập nhật số lượt truy cập
            val jsonStr = prefs.getString(KEY_VISITS, "{}") ?: "{}"
            val jsonObj = JSONObject(jsonStr)
            val currentCount = jsonObj.optInt(folderPath, 0)
            jsonObj.put(folderPath, currentCount + 1)

            // 2. Cập nhật danh sách gần đây (mới nhất ở đầu)
            val recentStr = prefs.getString(KEY_RECENT, "[]") ?: "[]"
            val oldArray = JSONArray(recentStr)
            val newArray = JSONArray().apply { put(folderPath) }
            for (i in 0 until oldArray.length()) {
                if (newArray.length() >= MAX_RECENT_STORED) break
                val p = oldArray.optString(i, "")
                if (p.isNotBlank() && p != folderPath) {
                    newArray.put(p)
                }
            }

            prefs.edit()
                .putString(KEY_VISITS, jsonObj.toString())
                .putString(KEY_RECENT, newArray.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Lấy danh sách tối đa [limit] thư mục được truy cập nhiều nhất (còn tồn tại),
     * loại trừ [excludePaths] trước khi lấy top.
     * Trả về danh sách Pair(FolderName, FolderAbsolutePath).
     */
    fun getTopVisitedFolders(
        context: Context,
        limit: Int = 5,
        excludePaths: Set<String> = emptySet()
    ): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, Int>>() // Pair(path, count)
        try {
            val prefs = getPrefs(context)
            val jsonStr = prefs.getString(KEY_VISITS, "{}") ?: "{}"
            val jsonObj = JSONObject(jsonStr)

            val keys = jsonObj.keys()
            while (keys.hasNext()) {
                val path = keys.next()
                if (path in excludePaths) continue
                val count = jsonObj.optInt(path, 0)
                if (count > 0 && File(path).let { it.exists() && it.isDirectory }) {
                    list.add(path to count)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Sắp xếp giảm dần theo lượt truy cập
        list.sortByDescending { it.second }

        return list.take(limit).map { (path, _) ->
            val name = File(path).name.ifBlank { path }
            name to path
        }
    }

    /**
     * Lấy danh sách tối đa [limit] thư mục mới vào gần đây nhất (còn tồn tại),
     * loại trừ [excludePaths] (bao gồm thư mục gốc, mặc định và TopVisited) để tránh trùng lặp.
     */
    fun getRecentFolders(
        context: Context,
        limit: Int = 5,
        excludePaths: Set<String> = emptySet()
    ): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        try {
            val prefs = getPrefs(context)
            val recentStr = prefs.getString(KEY_RECENT, "[]") ?: "[]"
            val array = JSONArray(recentStr)
            val seen = mutableSetOf<String>()

            for (i in 0 until array.length()) {
                if (result.size >= limit) break
                val path = array.optString(i, "")
                if (path.isBlank() || path in excludePaths || !seen.add(path)) continue
                val dir = File(path)
                if (dir.exists() && dir.isDirectory) {
                    val name = dir.name.ifBlank { path }
                    result.add(name to path)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }
}
