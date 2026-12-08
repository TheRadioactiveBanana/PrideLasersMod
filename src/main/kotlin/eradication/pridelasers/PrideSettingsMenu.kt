package eradication.pridelasers

import arc.Core
import arc.graphics.Color
import arc.scene.ui.Dialog
import arc.scene.ui.Label
import arc.scene.ui.TextArea
import arc.scene.ui.TextButton
import arc.scene.ui.layout.Scl
import eradication.pridelasers.config.PrideSettings
import mindustry.Vars
import mindustry.ui.Styles
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable.CheckSetting
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable.Setting
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable.SliderSetting
import kotlin.math.min

private const val flagTitle: String = "Pride Flag"
private const val randomFlagTitle: String = "Random per shot"
private const val advancedTitle: String = "Advanced settings"

internal class PrideSettingsMenu(private val mod: PrideLasersMod){
    fun install(){
        Vars.ui.settings.addCategory("Pride Lasers", ::addSettings)
    }

    private fun addSettings(table: SettingsTable){
        table.pref(object : CheckSetting(PrideSettings.enabledKey, PrideSettings.defaultEnabled, { mod.syncEnabled() }){
            override fun add(table: SettingsTable){
                mod.refresh()
                super.add(table)
            }
        }.apply {
            title = "Enable Pride Lasers"
            description = "Recolour laser, continuous laser and flame beams, and force projector shield backgrounds, with pride flags. Enabled by default during June unless disabled."
        })

        table.pref(SliderSetting(PrideSettings.shieldOpacityKey, PrideSettings.defaultOpacity, 0, 100, 5, { i -> "$i%" }, null).apply {
            title = "Shield flag opacity"
            description = "How strongly the pride flag shows through force projector shields. Higher values make the flag more prominent but hide more of the field."
        })

        table.pref(object : Setting(PrideSettings.flagKey){
            override fun add(table: SettingsTable){
                lateinit var button: TextButton

                button = table.button(flagLabel(), Styles.flatt){
                    showFlagMenu { button.setText(flagLabel()) }
                }.width(menuWidth(600f)).height(50f).left().get()

                addDesc(button)
                table.row()
            }
        }.apply {
            title = flagTitle
            description = "Choose a flag for configured units and force projectors."
        })

        table.pref(object : Setting(PrideSettings.advancedKey){
            override fun add(table: SettingsTable){
                val button = table.button(title, Styles.flatt){
                    showAdvanced(table::rebuild)
                }.width(menuWidth(500f)).height(50f).left().get()

                addDesc(button)
                table.row()
            }
        }.apply {
            title = advancedTitle
            description = "Edit beam and shield policies, custom flags and June auto-enable."
        })
    }

    private fun showFlagMenu(onSelected: Runnable){
        val dialog = Dialog(flagTitle, Styles.defaultDialog)

        fun select(id: String){
            PrideSettings.selectFlag(id)
            onSelected.run()
            dialog.hide()
        }

        dialog.cont.pane { pane ->
            pane.button(randomFlagTitle, Styles.flatt){
                select("random")
            }.growX().height(50f).row()

            for(flag in PridePalettes.flags){
                pane.button(flag.title, Styles.flatt){
                    select(flag.id)
                }.growX().height(50f).padTop(4f).row()
            }
        }.width(menuWidth(620f)).height(min(560f, Core.graphics.height / 1.3f / Scl.scl(1f))).row()

        dialog.addCloseButton()
        dialog.show()
    }

    private fun showAdvanced(onApplied: Runnable){
        val dialog = Dialog(advancedTitle, Styles.defaultDialog)
        val area = TextArea("")
        val error = Label("", Styles.outlineLabel)
        val width = menuWidth(620f)
        val height = min(420f, Core.graphics.height * 0.48f / Scl.scl(1f))
        val message = "Edit unit policies, shield policies and custom flags as JSON. Changes apply immediately."

        area.setOnlyFontChars(false)
        area.text = PrideSettings.editText()
        error.setColor(Color.scarlet)

        dialog.cont.add(message).left().wrap().width(width).padBottom(8f).row()
        dialog.cont.add(area).size(width, height).left().row()
        dialog.cont.add(error).left().wrap().width(width).padTop(6f).row()

        dialog.buttons.button("Cancel", Styles.flatt, dialog::hide).size(150f, 50f)
        dialog.buttons.button("Apply", Styles.flatt){
            try {
                PrideSettings.saveAdvanced(area.text)
            }catch(e: IllegalArgumentException){
                error.setText(e.message?.take(240) ?: "Invalid JSON settings.")
                return@button
            }

            onApplied.run()
            dialog.hide()
        }.size(150f, 50f)

        dialog.closeOnBack()
        dialog.show()
    }

    private fun flagLabel(): String {
        val title = PridePalettes.selected()?.title ?: randomFlagTitle

        return "$flagTitle: $title"
    }

    private fun menuWidth(max: Float): Float = min(max, Core.graphics.width / 1.2f / Scl.scl(1f))
}
