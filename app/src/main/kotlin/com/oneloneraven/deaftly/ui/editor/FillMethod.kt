package com.oneloneraven.deaftly.ui.editor

import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.ui.components.labelRes

enum class FillMethod(
    val type: PlaceholderType,
    val labelRes: Int,
    val detailRes: Int,
) {
    Type(PlaceholderType.Typing, R.string.editor_fill_type, R.string.editor_fill_type_detail),
    PickFromList(PlaceholderType.Choices, R.string.editor_fill_list, R.string.editor_fill_list_detail),
    Scan(PlaceholderType.Camera, R.string.editor_fill_scan, R.string.editor_fill_scan_detail),
    MyName(PlaceholderType.Typing, R.string.editor_fill_name, R.string.editor_fill_name_detail),
}

val DraftPlaceholder.fillMethod: FillMethod
    get() =
        when (type) {
            PlaceholderType.Choices -> FillMethod.PickFromList
            PlaceholderType.Camera -> FillMethod.Scan
            PlaceholderType.Typing -> if (fillsWith == null) FillMethod.Type else FillMethod.MyName
        }

fun DraftPlaceholder.filledBy(method: FillMethod): DraftPlaceholder =
    copy(
        type = method.type,
        fillsWith = if (method == FillMethod.MyName) fillsWith ?: PersonalField.FullName else null,
    )

fun PersonalField.labelRes(): Int =
    when (this) {
        PersonalField.FirstName -> R.string.editor_fills_with_first_name
        PersonalField.LastName -> R.string.editor_fills_with_last_name
        PersonalField.FullName -> R.string.editor_fills_with_full_name
        PersonalField.LegalName -> R.string.editor_fills_with_legal_name
    }
