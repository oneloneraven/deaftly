package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.settings.ThemeMode

internal fun MarkingLevelDto.toDomain(): MarkingLevel =
    when (this) {
        MarkingLevelDto.Off -> MarkingLevel.Off
        MarkingLevelDto.UnknownWords -> MarkingLevel.UnknownWords
        MarkingLevelDto.Tight -> MarkingLevel.Tight
        MarkingLevelDto.Medium -> MarkingLevel.Medium
    }

internal fun MarkingLevel.toDto(): MarkingLevelDto =
    when (this) {
        MarkingLevel.Off -> MarkingLevelDto.Off
        MarkingLevel.UnknownWords -> MarkingLevelDto.UnknownWords
        MarkingLevel.Tight -> MarkingLevelDto.Tight
        MarkingLevel.Medium -> MarkingLevelDto.Medium
    }

internal fun ThemeModeDto.toDomain(): ThemeMode =
    when (this) {
        ThemeModeDto.System -> ThemeMode.System
        ThemeModeDto.Light -> ThemeMode.Light
        ThemeModeDto.Dark -> ThemeMode.Dark
    }

internal fun ThemeMode.toDto(): ThemeModeDto =
    when (this) {
        ThemeMode.System -> ThemeModeDto.System
        ThemeMode.Light -> ThemeModeDto.Light
        ThemeMode.Dark -> ThemeModeDto.Dark
    }

internal fun ChatTextSizeDto.toDomain(): ChatTextSize =
    when (this) {
        ChatTextSizeDto.Small -> ChatTextSize.Small
        ChatTextSizeDto.Medium -> ChatTextSize.Medium
        ChatTextSizeDto.Large -> ChatTextSize.Large
        ChatTextSizeDto.ExtraLarge -> ChatTextSize.ExtraLarge
    }

internal fun ChatTextSize.toDto(): ChatTextSizeDto =
    when (this) {
        ChatTextSize.Small -> ChatTextSizeDto.Small
        ChatTextSize.Medium -> ChatTextSizeDto.Medium
        ChatTextSize.Large -> ChatTextSizeDto.Large
        ChatTextSize.ExtraLarge -> ChatTextSizeDto.ExtraLarge
    }

internal fun ShowSchemeDto.toDomain(): ShowScheme =
    when (this) {
        ShowSchemeDto.BlackOnWhite -> ShowScheme.BlackOnWhite
        ShowSchemeDto.WhiteOnBlack -> ShowScheme.WhiteOnBlack
        ShowSchemeDto.YellowOnBlack -> ShowScheme.YellowOnBlack
    }

internal fun ShowScheme.toDto(): ShowSchemeDto =
    when (this) {
        ShowScheme.BlackOnWhite -> ShowSchemeDto.BlackOnWhite
        ShowScheme.WhiteOnBlack -> ShowSchemeDto.WhiteOnBlack
        ShowScheme.YellowOnBlack -> ShowSchemeDto.YellowOnBlack
    }

internal fun ParticipantColourDto.toDomain(): ColourRole =
    when (this) {
        ParticipantColourDto.Red -> ColourRole.Red
        ParticipantColourDto.Orange -> ColourRole.Orange
        ParticipantColourDto.Gold -> ColourRole.Gold
        ParticipantColourDto.Green -> ColourRole.Green
        ParticipantColourDto.Blue -> ColourRole.Blue
        ParticipantColourDto.Indigo -> ColourRole.Indigo
    }

internal fun ColourRole.toDto(): ParticipantColourDto =
    when (this) {
        ColourRole.Red -> ParticipantColourDto.Red
        ColourRole.Orange -> ParticipantColourDto.Orange
        ColourRole.Gold -> ParticipantColourDto.Gold
        ColourRole.Green -> ParticipantColourDto.Green
        ColourRole.Blue -> ParticipantColourDto.Blue
        ColourRole.Indigo -> ParticipantColourDto.Indigo
    }
