package com.ngscaffolder.dialogs

import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import com.ngscaffolder.settings.PluginSettings
import com.ngscaffolder.util.NamingUtils
import javax.swing.JComponent
import javax.swing.JTextField

class SimpleLibDialog(
    dialogTitle: String,
    private val nameComment: String,
    private val showPrefix: Boolean = false,
    private val typeSuffix: String? = null,
) : DialogWrapper(true) {

    private val settings = PluginSettings.getInstance().state

    var libName: String = ""
    var prefix: String = settings.selectorPrefix
    var publishable: Boolean = false
    var addTypeSuffix: Boolean = true

    private lateinit var nameField: JTextField
    private var prefixField: JTextField? = null

    init {
        title = dialogTitle
        init()
    }

    fun getEffectiveName(): String {
        val name = libName.trim()
        return if (addTypeSuffix && typeSuffix != null) "$name-$typeSuffix" else name
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Name:") {
            textField()
                .bindText(::libName)
                .focused()
                .comment(nameComment)
                .also { nameField = it.component }
        }
        if (showPrefix) {
            row("Selector prefix:") {
                textField()
                    .bindText(::prefix)
                    .also { prefixField = it.component }
            }
        }
        if (typeSuffix != null) {
            row {
                checkBox("Add type suffix (-$typeSuffix)")
                    .bindSelected(::addTypeSuffix)
                    .comment("Library folder will be named e.g. order-$typeSuffix")
            }
        }
        separator()
        row {
            checkBox("Publishable")
                .bindSelected(::publishable)
                .comment("Allow library to be published to npm registry")
        }
    }

    override fun doValidate(): ValidationInfo? {
        val name = nameField.text.trim()
        if (name.isEmpty()) {
            return ValidationInfo("Name is required", nameField)
        }
        if (!NamingUtils.isKebabCase(name)) {
            return ValidationInfo("Name must be kebab-case (e.g. my-service)", nameField)
        }

        val shownPrefixField = prefixField

        if (shownPrefixField != null && !NamingUtils.isKebabCase(shownPrefixField.text.trim())) {
            return ValidationInfo(PREFIX_ERROR, shownPrefixField)
        }
        return null
    }
}
