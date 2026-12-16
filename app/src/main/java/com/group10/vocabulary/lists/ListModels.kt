package com.group10.vocabulary.lists

data class WordListSummary(
    val id: Long,
    val name: String,
    val wordCount: Int,
    val updatedAt: Long,
)

data class ListWordRow(
    val wordId: Long,
    val headword: String,
    val ipa: String,
    val primaryGlossVi: String?,
    val addedAt: Long,
)

data class WordListDetail(
    val id: Long,
    val name: String,
    val words: List<ListWordRow>,
)

data class ListMembershipToggle(
    val listId: Long,
    val name: String,
    val containsWord: Boolean,
)

enum class SaveWordOutcome {
    /** Word joined its first list: membership and a new Box 1 schedule were created together. */
    ADDED_NEW_SCHEDULE,

    /** Word joined an additional list; its existing schedule is untouched. */
    ADDED_EXISTING_SCHEDULE,

    /** The (list, word) pair already existed; nothing changed. */
    ALREADY_IN_LIST,
}

enum class ListNameProblem { EMPTY, TOO_LONG, DUPLICATE }

/** Raised (inside a [Result]) when a list name is rejected; [problem] drives inline UI messages. */
class ListNameException(val problem: ListNameProblem, message: String) : Exception(message)

class ListNotFoundException(listId: Long) : Exception("List $listId does not exist")
