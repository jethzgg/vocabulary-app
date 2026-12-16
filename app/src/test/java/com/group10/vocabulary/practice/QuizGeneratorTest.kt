package com.group10.vocabulary.practice

import com.group10.vocabulary.dictionary.DictionarySeedValidator
import com.group10.vocabulary.dictionary.PrimaryMeaningCandidate
import com.group10.vocabulary.dictionary.QuizWordSeed
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizGeneratorTest {
    private val generator = QuizGenerator()

    @Test
    fun fiveWordTravelFixtureProducesFiveFourOptionQuestionsFromSameList() = runBlocking {
        val source = FakeQuizDataSource(travelFixture())
        val listIds = listOf(1001L, 1002L, 1003L, 1004L, 1005L)

        val result = generator.generate(listIds, source, Random(7)) as QuizGenerationResult.Success

        assertEquals(5, result.questions.size)
        assertEquals(listIds.toSet(), result.questions.map { it.wordId }.toSet())
        val travelGlosses = travelFixture().map { it.seed.primaryGlossVi }.toSet()
        for (question in result.questions) {
            assertEquals(4, question.options.size)
            assertEquals(4, question.options.map(QuizOptionNormalizer::normalize).distinct().size)
            assertTrue(question.correctOptionText in question.options)
            assertTrue(question.options.all { it in travelGlosses })
        }
    }

    @Test
    fun capsQuizAtTenQuestionsAndAllowsNonSelectedListWordsAsTierOneDistractors() = runBlocking {
        val words = (1L..14L).map { id ->
            FakeWord(
                seed = QuizWordSeed(
                    wordId = id,
                    headword = "word-$id",
                    primaryGlossVi = "nghĩa $id",
                    secondaryGlossesVi = emptyList(),
                    equivalentGlossesVi = emptyList(),
                    primaryTopicIds = listOf(1L),
                ),
                ipa = "/w$id/",
            )
        } + FakeWord(
            seed = QuizWordSeed(99L, "outside", "ngoài danh sách", emptyList(), emptyList(), listOf(1L)),
            ipa = "/out/",
        )
        val source = FakeQuizDataSource(words)
        val listIds = (1L..14L).toList()

        val result = generator.generate(listIds, source, Random(42)) as QuizGenerationResult.Success

        assertEquals(10, result.questions.size)
        assertEquals(10, result.questions.map { it.wordId }.distinct().size)
        assertTrue(result.questions.all { q -> "ngoài danh sách" !in q.options })
    }

    @Test
    fun selectsDistractorsInStrictThreeTierOrder() = runBlocking {
        val target = FakeWord(
            seed = QuizWordSeed(1L, "target", "mục tiêu", emptyList(), emptyList(), listOf(10L)),
            ipa = "/t/",
        )
        val listPeer = FakeWord(
            seed = QuizWordSeed(2L, "listPeer", "cùng danh sách", emptyList(), emptyList(), listOf(20L)),
            ipa = "/l/",
        )
        val sharedTopic = FakeWord(
            seed = QuizWordSeed(3L, "topicPeer", "cùng chủ đề", emptyList(), emptyList(), listOf(10L)),
            ipa = "/p/",
        )
        val otherDict = FakeWord(
            seed = QuizWordSeed(4L, "other", "từ điển khác", emptyList(), emptyList(), listOf(30L)),
            ipa = "/o/",
        )
        val extraOther = FakeWord(
            seed = QuizWordSeed(5L, "extra", "nghĩa phụ thêm", emptyList(), emptyList(), listOf(40L)),
            ipa = "/e/",
        )
        val source = FakeQuizDataSource(listOf(target, listPeer, sharedTopic, otherDict, extraOther))

        // List has target (1L) and listPeer (2L); requesting only target as question via 1-word vs 2-word:
        val resultTwoWordList = generator.generate(listOf(1L, 2L), source, Random(1)) as QuizGenerationResult.Success
        val targetQuestion = resultTwoWordList.questions.single { it.wordId == 1L }
        assertTrue("cùng danh sách" in targetQuestion.options)
        assertTrue("cùng chủ đề" in targetQuestion.options)
        assertEquals(4, targetQuestion.options.size)

        // When target + listPeer + sharedTopic fill all 3 distractors, Tier 3 is not needed.
        val listPeer2 = FakeWord(
            seed = QuizWordSeed(6L, "listPeer2", "danh sách hai", emptyList(), emptyList(), listOf(50L)),
            ipa = "/l2/",
        )
        val sourceStrict = FakeQuizDataSource(listOf(target, listPeer, listPeer2, sharedTopic, otherDict))
        val strictResult = generator.generate(listOf(1L, 2L, 6L), sourceStrict, Random(3)) as QuizGenerationResult.Success
        val q = strictResult.questions.single { it.wordId == 1L }
        assertEquals(
            setOf("mục tiêu", "cùng danh sách", "danh sách hai", "cùng chủ đề"),
            q.options.toSet(),
        )
        assertFalse("từ điển khác" in q.options)
    }

    @Test
    fun excludesSecondaryMeaningsEquivalentGlossesAndNormalizedDuplicatesWhileKeepingDiacritics() = runBlocking {
        val target = FakeWord(
            seed = QuizWordSeed(
                wordId = 1001L,
                headword = "book",
                primaryGlossVi = "đặt chỗ",
                secondaryGlossesVi = listOf("quyển sách"),
                equivalentGlossesVi = listOf("giữ chỗ"),
                primaryTopicIds = listOf(1L),
            ),
            ipa = "/bʊk/",
        )
        val secondaryDup = FakeWord(
            seed = QuizWordSeed(2001L, "volume", "Quyển sách!", emptyList(), emptyList(), listOf(1L)),
            ipa = "/v/",
        )
        val equivalentDup = FakeWord(
            seed = QuizWordSeed(2002L, "reserve", "  GIỮ   CHỖ... ", emptyList(), emptyList(), listOf(1L)),
            ipa = "/r/",
        )
        val sameNormalized1 = FakeWord(
            seed = QuizWordSeed(2003L, "tone1", "tá", emptyList(), emptyList(), listOf(1L)),
            ipa = "/t1/",
        )
        val sameNormalizedDup = FakeWord(
            seed = QuizWordSeed(2004L, "tone1dup", "Tá!", emptyList(), emptyList(), listOf(1L)),
            ipa = "/t1d/",
        )
        val tone2 = FakeWord(
            seed = QuizWordSeed(2005L, "tone2", "tà", emptyList(), emptyList(), listOf(2L)),
            ipa = "/t2/",
        )
        val tone3 = FakeWord(
            seed = QuizWordSeed(2006L, "tone3", "tạ", emptyList(), emptyList(), listOf(2L)),
            ipa = "/t3/",
        )
        val source = FakeQuizDataSource(
            listOf(target, secondaryDup, equivalentDup, sameNormalized1, sameNormalizedDup, tone2, tone3),
        )

        val result = generator.generate(listOf(1001L), source, Random(5)) as QuizGenerationResult.Success
        val q = result.questions.single()

        assertEquals(4, q.options.size)
        assertFalse("Quyển sách!" in q.options)
        assertFalse("  GIỮ   CHỖ... " in q.options)
        assertEquals(1, q.options.count { QuizOptionNormalizer.normalize(it) == "tá" })
        assertTrue("tà" in q.options)
        assertTrue("tạ" in q.options)
    }

    @Test
    fun oneWordListFallsBackToDictionaryDistractors() = runBlocking {
        val source = FakeQuizDataSource(travelFixture())
        val result = generator.generate(listOf(1001L), source, Random(11)) as QuizGenerationResult.Success

        assertEquals(1, result.questions.size)
        val q = result.questions.single()
        assertEquals("itinerary", q.headword)
        assertEquals("/aɪˈtɪn.ər.ər.i/", q.ipa)
        assertEquals("lịch trình chuyến đi", q.correctOptionText)
        assertEquals(4, q.options.size)
        assertTrue(q.correctOptionText in q.options)
    }

    @Test
    fun degradesGracefullyToTwoOrThreeOptionsWhenDictionaryHasFewerMeanings() = runBlocking {
        val w1 = FakeWord(QuizWordSeed(1L, "one", "một", emptyList(), emptyList(), listOf(1L)), "/1/")
        val w2 = FakeWord(QuizWordSeed(2L, "two", "hai", emptyList(), emptyList(), listOf(1L)), "/2/")
        val w3 = FakeWord(QuizWordSeed(3L, "three", "ba", emptyList(), emptyList(), listOf(1L)), "/3/")

        val twoOptions = generator.generate(listOf(1L), FakeQuizDataSource(listOf(w1, w2)), Random(1))
        assertEquals(2, (twoOptions as QuizGenerationResult.Success).questions.single().options.size)

        val threeOptions = generator.generate(listOf(1L), FakeQuizDataSource(listOf(w1, w2, w3)), Random(1))
        assertEquals(3, (threeOptions as QuizGenerationResult.Success).questions.single().options.size)
    }

    @Test
    fun abortsEntireQuizWhenAnySelectedWordHasFewerThanTwoChoices() = runBlocking {
        val emptyResult = generator.generate(emptyList(), FakeQuizDataSource(travelFixture()), Random(1))
        assertEquals(QuizGenerationResult.InsufficientDistinctMeanings, emptyResult)

        val w1 = FakeWord(QuizWordSeed(1L, "one", "nghĩa duy nhất", emptyList(), emptyList(), listOf(1L)), "/1/")
        val w2 = FakeWord(QuizWordSeed(2L, "two", "nghĩa duy nhất!", emptyList(), emptyList(), listOf(1L)), "/2/")
        val abortResult = generator.generate(listOf(1L, 2L), FakeQuizDataSource(listOf(w1, w2)), Random(1))
        assertEquals(QuizGenerationResult.InsufficientDistinctMeanings, abortResult)
    }

    @Test
    fun seededRandomProducesDeterministicQuestionAndOptionOrder() = runBlocking {
        val source = FakeQuizDataSource(travelFixture())
        val listIds = listOf(1001L, 1002L, 1003L, 1004L, 1005L)

        val first = generator.generate(listIds, source, Random(2026))
        val second = generator.generate(listIds, source, Random(2026))

        assertEquals(first, second)
    }

    @Test
    fun bundledDictionarySeedSupportsFourOptionQuizForEveryWord() = runBlocking {
        val seedFile = listOf(
            File("src/main/assets/dictionary_seed.json"),
            File("app/src/main/assets/dictionary_seed.json"),
        ).first { it.exists() }
        val catalog = DictionarySeedValidator().validate(seedFile.readText(), requireBundledCatalog = true)

        val fakeWords = catalog.words.map { word ->
            val primary = word.meanings.single { it.primary }
            val secondary = word.meanings.filterNot { it.primary }.map { it.glossVi }
            val equivalents = word.meanings.flatMap { it.equivalentGlossesVi }.distinct()
            FakeWord(
                seed = QuizWordSeed(
                    wordId = word.id,
                    headword = word.headword,
                    primaryGlossVi = primary.glossVi,
                    secondaryGlossesVi = secondary,
                    equivalentGlossesVi = equivalents,
                    primaryTopicIds = primary.topicIds,
                ),
                ipa = word.ipa,
            )
        }
        val source = FakeQuizDataSource(fakeWords)

        for (word in catalog.words) {
            val result = generator.generate(listOf(word.id), source, Random(word.id))
            assertTrue("Expected Success for ${word.headword} (${word.id})", result is QuizGenerationResult.Success)
            val q = (result as QuizGenerationResult.Success).questions.single()
            assertEquals("Expected 4 options for ${word.headword}", 4, q.options.size)
            assertTrue("Expected non-blank IPA for ${word.headword}", q.ipa.isNotBlank())
        }
    }

    private fun travelFixture(): List<FakeWord> = listOf(
        FakeWord(
            QuizWordSeed(1001L, "itinerary", "lịch trình chuyến đi", emptyList(), emptyList(), listOf(1L)),
            "/aɪˈtɪn.ər.ər.i/",
        ),
        FakeWord(
            QuizWordSeed(1002L, "boarding pass", "thẻ lên máy bay", emptyList(), emptyList(), listOf(1L)),
            "/ˈbɔː.dɪŋ pɑːs/",
        ),
        FakeWord(
            QuizWordSeed(1003L, "luggage", "hành lý", emptyList(), emptyList(), listOf(1L)),
            "/ˈlʌɡ.ɪdʒ/",
        ),
        FakeWord(
            QuizWordSeed(1004L, "accommodation", "chỗ ở", emptyList(), emptyList(), listOf(1L)),
            "/əˌkɒm.əˈdeɪ.ʃən/",
        ),
        FakeWord(
            QuizWordSeed(1005L, "passport", "hộ chiếu", emptyList(), emptyList(), listOf(1L)),
            "/ˈpɑːs.pɔːt/",
        ),
    )

    private data class FakeWord(val seed: QuizWordSeed, val ipa: String)

    private class FakeQuizDataSource(words: List<FakeWord>) : QuizDictionaryDataSource {
        private val byId = words.associateBy { it.seed.wordId }

        override suspend fun getQuizWordData(wordIds: List<Long>): List<QuizWordSeed> =
            wordIds.distinct().mapNotNull { byId[it]?.seed }

        override suspend fun getAllPrimaryMeanings(): List<PrimaryMeaningCandidate> =
            byId.values.map {
                PrimaryMeaningCandidate(
                    wordId = it.seed.wordId,
                    glossVi = it.seed.primaryGlossVi,
                    topicIds = it.seed.primaryTopicIds,
                )
            }

        override suspend fun getWordIpa(wordId: Long): String = byId[wordId]?.ipa.orEmpty()
    }
}
