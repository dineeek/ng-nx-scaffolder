package com.ngscaffolder.dialogs

import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.dsl.builder.*
import com.ngscaffolder.settings.PluginSettings
import com.ngscaffolder.util.NamingUtils
import javax.swing.JComponent
import javax.swing.JTextField

internal const val PREFIX_ERROR = "Selector prefix must be kebab-case (e.g. app)"

class FeatureLibDialog : DialogWrapper(true) {

    private val settings = PluginSettings.getInstance().state

    var libName: String = ""
    var prefix: String = settings.selectorPrefix
    var addTypeSuffix: Boolean = true
    var hasStore: Boolean = true
    var hasFacade: Boolean = false
    var hasForm: Boolean = false
    var hasRouting: Boolean = false
    var publishable: Boolean = false

    private lateinit var nameField: JTextField

    init {
        title = "New Feature Library"
        init()
    }

    fun getEffectiveName(): String {
        val name = libName.trim()
        return if (addTypeSuffix) "$name-feature" else name
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Name:") {
            textField()
                .bindText(::libName)
                .focused()
                .comment("e.g. user-profile, checkout, order-details")
                .also { nameField = it.component }
                .validationOnInput {
                    val name = it.text.trim()
                    when {
                        name.isEmpty() -> ValidationInfo("Name is required", it)
                        !NamingUtils.isKebabCase(name) ->
                            ValidationInfo("Name must be kebab-case (e.g. my-feature)", it)
                        else -> null
                    }
                }
                .validationOnApply {
                    val name = it.text.trim()
                    when {
                        name.isEmpty() -> ValidationInfo("Name is required", it)
                        !NamingUtils.isKebabCase(name) ->
                            ValidationInfo("Name must be kebab-case (e.g. my-feature)", it)
                        else -> null
                    }
                }
        }
        row("Selector prefix:") {
            textField()
                .bindText(::prefix)
                .validationOnInput {
                    if (NamingUtils.isKebabCase(it.text.trim())) null else ValidationInfo(PREFIX_ERROR, it)
                }
                .validationOnApply {
                    if (NamingUtils.isKebabCase(it.text.trim())) null else ValidationInfo(PREFIX_ERROR, it)
                }
        }
        row {
            checkBox("Add type suffix (-feature)")
                .bindSelected(::addTypeSuffix)
                .comment("Library folder will be named e.g. user-profile-feature")
        }
        separator()
        row {
            checkBox("Publishable")
                .bindSelected(::publishable)
                .comment("Allow library to be published to npm registry")
        }
        separator()
        row {
            checkBox("Store (signalStore)")
                .bindSelected(::hasStore)
        }
        row {
            checkBox("Facade service")
                .bindSelected(::hasFacade)
        }
        row {
            checkBox("Form service")
                .bindSelected(::hasForm)
        }
        row {
            checkBox("Routing")
                .bindSelected(::hasRouting)
        }
    }
}
