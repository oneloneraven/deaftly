package com.oneloneraven.deaftly.core.chat

public data class ChatProfile(
    val name: String? = null,
    val colour: ColourRole = ColourRole.Indigo,
    val otherColour: ColourRole = ColourRole.Orange,
) {
    public fun startConversation(): Conversation {
        val a = Participant(ParticipantId.A, colour, name)
        val b = Participant.defaultB().copy(colour = if (otherColour == colour) firstColourOtherThan(colour) else otherColour)
        return Conversation(a, b)
    }

    private fun firstColourOtherThan(taken: ColourRole): ColourRole = ColourRole.entries.first { it != taken }
}
