package com.example.skupsie.data

import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface QuoteCache {
    suspend fun read(): Quote?
    suspend fun write(quote: Quote): Boolean
}

/** Jeden mały plik prywatny. Uszkodzony cache jest ignorowany. */
class FileQuoteCache(private val file: File) : QuoteCache {
    override suspend fun read(): Quote? = withContext(Dispatchers.IO) {
        try {
            if (!file.exists() || file.length() > 64 * 1024) return@withContext null
            val o = JsonParser.parseString(file.readText(Charsets.UTF_8)).asJsonObject
            val original = o.get("original").asString
            val author = o.get("author").asString
            if (original.isBlank() || author.isBlank()) return@withContext null
            Quote(original, o.get("polish")?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() },
                author, fetchedAt = o.get("fetchedAt").asLong)
        } catch (_: Exception) { null }
    }

    override suspend fun write(quote: Quote): Boolean = withContext(Dispatchers.IO) {
        val temp = File(file.parentFile, file.name + ".tmp")
        try {
            val json = Gson().toJson(quote)
            if (json.toByteArray(Charsets.UTF_8).size > 64 * 1024) return@withContext false
            file.parentFile?.mkdirs()
            temp.writeText(json, Charsets.UTF_8)
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            true
        } catch (_: Exception) { temp.delete(); false }
    }
}
