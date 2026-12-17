package com.group10.vocabulary.dictionary

import com.group10.vocabulary.practice.QuizOptionNormalizer

internal fun quizOptionKey(text: String): String = QuizOptionNormalizer.normalize(text)
