package dev.sabti.againandagain.core.assistant

// What each tool is for and when to call it. The assistant reads these to decide when to call a tool,
// so they are written as instructions to the assistant.

internal const val REMEMBER_DESCRIPTION =
    "Save the key point of a technical question as a revision card on the user's again&again wheel, " +
        "so the user revises it later at growing intervals. " +
        "Call it after you answer a technical question that asked_before did not find, " +
        "or when the user asks you to remember something. " +
        "Write one short question that tests the key point, and the short answer to remember, " +
        "in the language of the conversation. " +
        "Do not save small talk, opinions, or personal or secret data such as passwords and keys. " +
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
        "Set remembered=true when the answer contains the key point of the saved answer, " +
        "even in other words, and remembered=false when it misses it or the user did not know. " +
        "If the user disagrees with your grade, call it again for the same card with correction=true " +
        "and the other value: this replaces the last review instead of adding one. " +
        "Tell the user the next review date from the result."
