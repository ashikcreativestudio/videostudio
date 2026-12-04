package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

object NoticeAssetLoader {
    fun loadNotices(context: Context): List<String> {
        val noticeFiles = listOf("বিজ্ঞপ্তি.txt", "বিজ্ঞপ্তি-2.txt", "notice.txt", "notice-2.txt")
        val lines = mutableListOf<String>()
        for (name in noticeFiles) {
            runCatching {
                context.assets.open(name).bufferedReader(Charsets.UTF_8).useLines { seq ->
                    seq.map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .forEach { lines.add(it) }
                }
            }
        }
        return lines
    }

    fun loadSliderAssetNames(context: Context): List<String> {
        val list = runCatching { context.assets.list("")?.toList() ?: emptyList() }.getOrDefault(emptyList())
        return list.filter {
            it.startsWith("Slider_", ignoreCase = true) &&
                (it.endsWith(".png", true) || it.endsWith(".jpg", true) || it.endsWith(".webp", true))
        }.sorted()
    }

    fun loadAssetBitmap(context: Context, assetName: String): Bitmap? {
        return runCatching {
            context.assets.open(assetName).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }
}
