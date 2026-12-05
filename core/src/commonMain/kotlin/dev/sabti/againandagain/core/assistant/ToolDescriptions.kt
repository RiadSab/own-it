package dev.sabti.againandagain.core.assistant

// How the assistant should use the wheel, and what each tool is for and when to call it. The assistant reads these to decide when to call a tool,
// so they are written as instructions to the assistant.

internal const val REMEMBER_DESCRIPTION =
    "Save the key point of a technical question as a revision card on the user's \"own it\" wheel, " +
        "so the user revises it later at growing intervals. " +
        "Call it after you answer a technical question that asked_before did not find, " +
        "or when the user asks you to remember something. " +
        "Write one short question that tests the key point, and the short answer to remember, " +
        "in the language of the conversation. " +
        "Do not save small talk, opinions, or personal or secret data such as passwords and keys. " +
        "Keep the existing topic name when discussing it again. Do not save a second card for the same concept " +
        "just because the wording or answer changed. Identical content returns the existing card. " +
        "If related cards are returned, nothing was saved: compare them and reuse the existing card if it covers " +
        "the concept. Only for a distinct concept, retry with their ids in distinct_from and explain the " +
        "difference in distinction. Never use these fields just to bypass a duplicate warning. " +
        "Then tell the user in one sentence that the card was saved and when it is first reviewed."

internal const val ASKED_BEFORE_DESCRIPTION =
    "Look for cards the user saved earlier about the same question. " +
        "Call it before you answer any technical question from the user. " +
        "Send 3 to 8 keywords and synonyms that the saved card might use, " +
        "for example [\"REQUIRES_NEW\", \"propagation\", \"nested transaction\", \"suspend\"]. " +
        "If one of the returned cards covers the user's question, even in other words: " +
        "tell the user they asked this before and when, ask them to try to answer first, " +
        "and do not reveal the saved answer. When they answer, compare their answer with the saved one, " +
        "say what was right and what was missing, and call record_answer. " +
        "If the user prefers not to answer, give the answer and call record_answer with remembered=false. " +
        "If no card covers the question, answer it normally and save it with remember."

internal const val DUE_TODAY_DESCRIPTION =
    "List the cards due for review today, in the order of the wheel. " +
        "Call it when the user wants to revise, asks to be quizzed, or asks what is due. " +
        "Ask the questions one at a time and wait for each answer. " +
        "Never show a saved answer before the user has tried. " +
        "After each answer, compare it with the saved answer, tell the user the result, " +
        "and call record_answer before asking the next question."

internal const val RECORD_ANSWER_DESCRIPTION =
    "Record how the user answered a card's question in the chat, which reschedules the card. " +
        "Call it once after each answer to a question from asked_before or due_today. " +
        "For a chapter, ask all its questions first, then grade the chapter once with the chapter's id. " +
        "Set remembered=true when the answer contains the key point of the saved answer, " +
        "even in other words, and remembered=false when it misses it or the user did not know. " +
        "If the user disagrees with your grade, call it again for the same card with correction=true " +
        "and the other value: this replaces the last review instead of adding one. " +
        "Tell the user the next review date from the result."

internal const val SERVER_INSTRUCTIONS =
    "\"own it\" is the user's revision wheel for technical knowledge. Use its tools in every conversation:\n" +
        "1. Before you answer a technical question (programming, frameworks, tools, databases, systems), " +
        "call asked_before with 3 to 8 keywords and synonyms for it.\n" +
        "2. If a returned card covers the question, even in other words, do not answer yet: " +
        "tell the user they asked this before and when, ask them to answer first, " +
        "compare their answer with the saved one, then call record_answer.\n" +
        "3. Otherwise answer the question, then call remember once with its key point " +
        "as one short question and a short answer. Keep topic names consistent. Reuse an existing card for " +
        "the same concept, including reworded questions or corrected answers. If remember returns related " +
        "cards, nothing was saved: compare them. Retry with distinct_from ids and a distinction only when " +
        "the new card tests a different concept. Never blindly retry to bypass this check.\n" +
        "4. When the user wants to revise or be quizzed, call due_today and ask the questions one at a time.\n" +
        "5. If the user disagrees with a grade, call record_answer again with correction=true.\n" +
        "6. When asked_before or remember shows several saved cards that together cover one subject, such as the " +
        "parts of one system's architecture, call suggest_chapter with a short title and their ids. " +
        "The user accepts or dismisses the chapter in the app."

internal const val SUGGEST_CHAPTER_DESCRIPTION =
    "Propose that several saved cards become one chapter: one item on the wheel, revised as a whole with one " +
        "schedule, for example every card about the Systole architecture. " +
        "Call it when asked_before or remember shows two or more cards on their own that together cover one " +
        "subject. Use the card ids they returned, and a short title for the subject. " +
        "Nothing changes on the wheel until the user accepts the chapter in the app; they can also dismiss it. " +
        "Tell the user in one sentence that you suggested the chapter."
