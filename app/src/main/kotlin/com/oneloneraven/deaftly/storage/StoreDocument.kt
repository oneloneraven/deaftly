package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.template.Join
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.Placeholder
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.core.template.Template
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

const val STORE_VERSION = 2

@Serializable
data class StoreDocument(
    val version: Int,
    val templates: List<TemplateDto>,
    val settings: SettingsDto,
    val builtInsReceived: Map<String, String> = emptyMap(),
    val pinnedOrder: List<String> = emptyList(),
) {
    companion object {
        fun seeded(builtIns: List<Template>): StoreDocument =
            StoreDocument(STORE_VERSION, emptyList(), SettingsDto()).reconcileBuiltIns(builtIns)
    }
}

@Serializable
data class SettingsDto(
    val showScheme: ShowSchemeDto? = null,
    val showTextSize: ShowTextSizeDto? = null,
    val chatName: String? = null,
    val chatColour: ParticipantColourDto? = null,
    val chatOtherColour: ParticipantColourDto? = null,
    val firstRunDone: Boolean = false,
    val chatTextSize: ChatTextSizeDto? = null,
    val chatSidesSwapped: Boolean = false,
    val transcribeBannerFacesThem: Boolean = true,
    val transcribeBannerHidden: Boolean = false,
    val themeMode: ThemeModeDto? = null,
    val firstName: String = "",
    val lastName: String = "",
    val legalNameDiffers: Boolean = false,
    val legalName: String = "",
    val useFirstNameInChats: Boolean = false,
    val markingLevel: MarkingLevelDto? = null,
    val keepScreenOn: Boolean = true,
    val hideFillerWords: Boolean = true,
    val hubWelcomeHidden: Boolean = false,
    val highContrast: Boolean = false,
    val rotateWithPhone: Boolean = false,
)

@Serializable
enum class ShowTextSizeDto {
    @SerialName("small")
    Small,

    @SerialName("medium")
    Medium,

    @SerialName("large")
    Large,
}

@Serializable
enum class ChatTextSizeDto {
    @SerialName("small")
    Small,

    @SerialName("medium")
    Medium,

    @SerialName("large")
    Large,

    @SerialName("extra_large")
    ExtraLarge,
}

@Serializable
enum class ThemeModeDto {
    @SerialName("system")
    System,

    @SerialName("light")
    Light,

    @SerialName("dark")
    Dark,
}

@Serializable
enum class ShowSchemeDto {
    @SerialName("black-on-white")
    BlackOnWhite,

    @SerialName("white-on-black")
    WhiteOnBlack,

    @SerialName("yellow-on-black")
    YellowOnBlack,
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
enum class ParticipantColourDto {
    @SerialName("red")
    @JsonNames("rose")
    Red,

    @SerialName("orange")
    @JsonNames("person-b")
    Orange,

    @SerialName("gold")
    Gold,

    @SerialName("green")
    @JsonNames("teal", "forest", "berry")
    Green,

    @SerialName("blue")
    Blue,

    @SerialName("indigo")
    @JsonNames("accent")
    Indigo,
}

@Serializable
data class TemplateDto(
    val id: String,
    val title: String,
    val category: String,
    val body: String,
    val pinned: Boolean = false,
    val builtIn: Boolean = false,
    val placeholders: List<PlaceholderDto> = emptyList(),
)

@Serializable
data class PlaceholderDto(
    val key: String,
    val label: String,
    val type: PlaceholderTypeDto,
    val options: List<String> = emptyList(),
    val repeatable: Boolean = false,
    val join: JoinDto = JoinDto.And,
    val fillsWith: PersonalFieldDto? = null,
)

@Serializable
enum class JoinDto {
    @SerialName("and")
    And,

    @SerialName("or")
    Or,
}

@Serializable
enum class PersonalFieldDto {
    @SerialName("first-name")
    FirstName,

    @SerialName("last-name")
    LastName,

    @SerialName("full-name")
    FullName,

    @SerialName("legal-name")
    LegalName,
}

@Serializable
enum class PlaceholderTypeDto {
    @SerialName("choices")
    Choices,

    @SerialName("typing")
    Typing,

    @SerialName("camera")
    Camera,
}

fun Template.toDto(): TemplateDto = TemplateDto(id, title, category, body, pinned, builtIn, placeholders.values.map(Placeholder::toDto))

fun TemplateDto.toDomain(): Template =
    Template(id, title, category, body, pinned, builtIn, placeholders.map(PlaceholderDto::toDomain).associateBy { it.key })

private fun Placeholder.toDto(): PlaceholderDto =
    PlaceholderDto(
        key = key,
        label = label,
        type =
            when (type) {
                PlaceholderType.Choices -> PlaceholderTypeDto.Choices
                PlaceholderType.Typing -> PlaceholderTypeDto.Typing
                PlaceholderType.Camera -> PlaceholderTypeDto.Camera
            },
        options = options,
        repeatable = repeatable,
        join =
            when (join) {
                Join.And -> JoinDto.And
                Join.Or -> JoinDto.Or
            },
        fillsWith =
            when (fillsWith) {
                PersonalField.FirstName -> PersonalFieldDto.FirstName
                PersonalField.LastName -> PersonalFieldDto.LastName
                PersonalField.FullName -> PersonalFieldDto.FullName
                PersonalField.LegalName -> PersonalFieldDto.LegalName
                null -> null
            },
    )

private fun PlaceholderDto.toDomain(): Placeholder =
    Placeholder(
        key = key,
        label = label,
        type =
            when (type) {
                PlaceholderTypeDto.Choices -> PlaceholderType.Choices
                PlaceholderTypeDto.Typing -> PlaceholderType.Typing
                PlaceholderTypeDto.Camera -> PlaceholderType.Camera
            },
        options = options,
        repeatable = repeatable,
        join =
            when (join) {
                JoinDto.And -> Join.And
                JoinDto.Or -> Join.Or
            },
        fillsWith =
            when (fillsWith) {
                PersonalFieldDto.FirstName -> PersonalField.FirstName
                PersonalFieldDto.LastName -> PersonalField.LastName
                PersonalFieldDto.FullName -> PersonalField.FullName
                PersonalFieldDto.LegalName -> PersonalField.LegalName
                null -> null
            },
    )

@Serializable
enum class MarkingLevelDto {
    @SerialName("off")
    Off,

    @SerialName("unknown_words")
    UnknownWords,

    @SerialName("tight")
    Tight,

    @SerialName("medium")
    Medium,
}
