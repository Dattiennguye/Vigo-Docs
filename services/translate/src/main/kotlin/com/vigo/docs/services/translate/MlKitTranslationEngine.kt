package com.vigo.docs.services.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.vigo.docs.domain.translate.ModelMissingException
import com.vigo.docs.domain.translate.TextChunker
import com.vigo.docs.domain.translate.TranslationEngine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dịch trên thiết bị bằng ML Kit Translation.
 * - Nội dung tài liệu KHÔNG rời khỏi máy; mạng chỉ dùng để tải gói ngôn ngữ (một lần).
 * - Dịch giữa hai ngôn ngữ không phải tiếng Anh: ML Kit tự đi vòng qua tiếng Anh.
 */
@Singleton
class MlKitTranslationEngine @Inject constructor() : TranslationEngine {

    override val languages: List<String> = TranslateLanguage.getAllLanguages().sorted()
    override val builtIn: String = TranslateLanguage.ENGLISH

    private val manager = RemoteModelManager.getInstance()
    private val identifier by lazy {
        LanguageIdentification.getClient(LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.4f).build())
    }
    private val translators = LinkedHashMap<String, Translator>()
    private val lock = Mutex()

    override suspend fun detect(text: String): String? {
        val sample = text.take(2000).trim()
        if (sample.length < 3) return null
        val tag = identifier.identifyLanguage(sample).await()
        if (tag == "und") return null
        return TranslateLanguage.fromLanguageTag(tag)
    }

    override suspend fun downloaded(): Set<String> =
        manager.getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.toSet() + builtIn

    override suspend fun download(language: String, wifiOnly: Boolean) {
        if (language == builtIn) return
        val cond = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
        manager.download(TranslateRemoteModel.Builder(language).build(), cond).await()
    }

    override suspend fun delete(language: String) {
        if (language == builtIn) return
        lock.withLock {
            translators.entries.removeAll { (k, v) -> (language in k.split('>')).also { if (it) v.close() } }
        }
        manager.deleteDownloadedModel(TranslateRemoteModel.Builder(language).build()).await()
    }

    private suspend fun translator(from: String, to: String): Translator = lock.withLock {
        val key = "$from>$to"
        translators[key]?.let { return@withLock it }
        val missing = listOf(from, to).filter { it != builtIn } - downloaded()
        if (missing.isNotEmpty()) throw ModelMissingException(missing)
        val t = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
        translators[key] = t
        // giữ tối đa 3 cặp để tiết kiệm RAM
        while (translators.size > 3) {
            val first = translators.keys.first()
            translators.remove(first)?.close()
        }
        t
    }

    override suspend fun translate(text: String, from: String, to: String): String {
        if (from == to || text.isBlank()) return text
        val t = translator(from, to)
        // dịch theo từng dòng để giữ cấu trúc; dòng dài chia nhỏ theo câu
        val out = StringBuilder()
        text.split('\n').forEachIndexed { i, line ->
            if (i > 0) out.append('\n')
            if (line.isBlank()) { out.append(line); return@forEachIndexed }
            TextChunker.chunks(line).forEachIndexed { k, chunk ->
                if (k > 0) out.append(' ')
                out.append(t.translate(chunk).await().trim())
            }
        }
        return out.toString()
    }
}
