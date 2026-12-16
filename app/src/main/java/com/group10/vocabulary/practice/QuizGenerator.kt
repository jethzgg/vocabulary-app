package com.group10.vocabulary.practice

import com.group10.vocabulary.dictionary.DictionaryRepository
import com.group10.vocabulary.dictionary.PrimaryMeaningCandidate
import com.group10.vocabulary.dictionary.QuizWordSeed
import kotlin.random.Random
import kotlinx.coroutines.flow.first

interface QuizDictionaryDataSource {
    suspend fun getQuizWordData(wordIds: List<Long>): List<QuizWordSeed>
    suspend fun getAllPrimaryMeanings(): List<PrimaryMeaningCandidate>
    suspend fun getWordIpa(wordId: Long): String
}

class DictionaryRepositoryQuizDataSource(
    private val repository: DictionaryRepository,
) : QuizDictionaryDataSource {
    override suspend fun getQuizWordData(wordIds: List<Long>): List<QuizWordSeed> =
        repository.getQuizWordData(wordIds)

    override suspend fun getAllPrimaryMeanings(): List<PrimaryMeaningCandidate> =
        repository.getAllPrimaryMeanings()

    override suspend fun getWordIpa(wordId: Long): String =
        repository.getWordDetail(wordId).first()?.ipa.orEmpty()
}

/**
 * Generates up to [MAX_QUESTIONS] multiple-choice questions for Quick Quiz using 3-tier
 * distractor priority (same list -> shared primary topic -> remaining dictionary) and
 * validates that every selected target has at least 2 distinct choices before returning success.
 */
class QuizGenerator {
    suspend fun generate(
        listWordIds: List<Long>,
        dictionaryRepository: DictionaryRepository,
        random: Random = Random.Default,
    ): QuizGenerationResult = generate(
        listWordIds = listWordIds,
        dataSource = DictionaryRepositoryQuizDataSource(dictionaryRepository),
        random = random,
    )

    suspend fun generate(
        listWordIds: List<Long>,
        dataSource: QuizDictionaryDataSource,
        random: Random = Random.Default,
    ): QuizGenerationResult {
        val distinctListIds = listWordIds.distinct()
        if (distinctListIds.isEmpty()) return QuizGenerationResult.InsufficientDistinctMeanings

        val selectedIds = distinctListIds.shuffled(random).take(MAX_QUESTIONS)
        val seedsById = dataSource.getQuizWordData(selectedIds).associateBy { it.wordId }
        if (seedsById.size != selectedIds.size) {
            return QuizGenerationResult.InsufficientDistinctMeanings
        }

        val allPrimary = dataSource.getAllPrimaryMeanings()
        val listIdSet = distinctListIds.toSet()
        val questions = ArrayList<QuizQuestionSnapshot>(selectedIds.size)

        for (wordId in selectedIds) {
            val target = seedsById.getValue(wordId)
            val distractors = selectDistractors(target, listIdSet, allPrimary, random)
            if (distractors.size < MIN_DISTRACTORS) {
                return QuizGenerationResult.InsufficientDistinctMeanings
            }
            val options = (listOf(target.primaryGlossVi) + distractors).shuffled(random)
            questions += QuizQuestionSnapshot(
                wordId = target.wordId,
                headword = target.headword,
                ipa = dataSource.getWordIpa(target.wordId),
                correctOptionText = target.primaryGlossVi,
                options = options,
            )
        }

        return QuizGenerationResult.Success(questions)
    }

    private fun selectDistractors(
        target: QuizWordSeed,
        listIdSet: Set<Long>,
        allPrimary: List<PrimaryMeaningCandidate>,
        random: Random,
    ): List<String> {
        val correctKey = QuizOptionNormalizer.normalize(target.primaryGlossVi)
        if (correctKey.isEmpty()) return emptyList()

        val blockedKeys = buildBlockedKeys(correctKey, target)
        val targetTopicSet = target.primaryTopicIds.toSet()

        val tier1SameList = mutableListOf<PrimaryMeaningCandidate>()
        val tier2SharedTopic = mutableListOf<PrimaryMeaningCandidate>()
        val tier3Dictionary = mutableListOf<PrimaryMeaningCandidate>()

        for (candidate in allPrimary) {
            if (candidate.wordId == target.wordId) continue
            when {
                candidate.wordId in listIdSet -> tier1SameList += candidate
                candidate.topicIds.any { it in targetTopicSet } -> tier2SharedTopic += candidate
                else -> tier3Dictionary += candidate
            }
        }

        val distractors = ArrayList<String>(MAX_DISTRACTORS)
        for (tier in listOf(tier1SameList, tier2SharedTopic, tier3Dictionary)) {
            for (candidate in tier.shuffled(random)) {
                val key = QuizOptionNormalizer.normalize(candidate.glossVi)
                if (key.isEmpty() || !blockedKeys.add(key)) continue
                distractors += candidate.glossVi
                if (distractors.size == MAX_DISTRACTORS) return distractors
            }
        }
        return distractors
    }

    private fun buildBlockedKeys(correctKey: String, target: QuizWordSeed): MutableSet<String> {
        val blocked = mutableSetOf(correctKey)
        target.secondaryGlossesVi.forEach { gloss ->
            val key = QuizOptionNormalizer.normalize(gloss)
            if (key.isNotEmpty()) blocked += key
        }
        target.equivalentGlossesVi.forEach { gloss ->
            val key = QuizOptionNormalizer.normalize(gloss)
            if (key.isNotEmpty()) blocked += key
        }
        return blocked
    }

    companion object {
        const val MAX_QUESTIONS = 10
        const val MAX_DISTRACTORS = 3
        const val MIN_DISTRACTORS = 1
    }
}
