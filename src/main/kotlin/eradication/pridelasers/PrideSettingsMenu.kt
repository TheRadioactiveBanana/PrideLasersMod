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
import kotlin.math.min

internal class PrideSettingsMenu(private val mod: PrideLasersMod){
    fun install(){
        Vars.ui.settings.addCategory(bundle("pridelasers.name", "Pride Lasers"), ::addSettings)
    }

    private fun addSettings(table: SettingsTable){
        table.pref(object : CheckSetting(PrideSettings.enabledKey, PrideSettings.defaultEnabled, { mod.syncEnabled() }){
            override fun add(table: SettingsTable){
                mod.refresh()
                super.add(table)
            }
        })

        table.sliderPref(PrideSettings.shieldOpacityKey, PrideSettings.defaultOpacity, 0, 100, 5){ i -> "$i%" }

        table.pref(object : Setting(PrideSettings.flagKey){
            override fun add(table: SettingsTable){
                lateinit var button: TextButton

                button = table.button(flagLabel(), Styles.flatt){
                    showFlagMenu { button.setText(flagLabel()) }
                }.width(menuWidth(600f)).height(50f).left().get()

                addDesc(button)
                table.row()
            }
        })

        table.pref(object : Setting(PrideSettings.advancedKey){
            override fun add(table: SettingsTable){
                val button = table.button(title, Styles.flatt){
                    showAdvanced(table::rebuild)
                }.width(menuWidth(500f)).height(50f).left().get()

                addDesc(button)
                table.row()
            }
        })
    }

    private fun showFlagMenu(onSelected: Runnable){
        val dialog = Dialog(bundle("pridelasers.flag.title", "Pride Flag"), Styles.defaultDialog)

        fun select(id: String){
            PrideSettings.selectFlag(id)
            onSelected.run()
            dialog.hide()
        }

        dialog.cont.pane { pane ->
            pane.button(bundle("pridelasers.flag.random", "Random per shot"), Styles.flatt){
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
        val dialog = Dialog(bundle("setting.pride-lasers-advanced.name", "Advanced settings"), Styles.defaultDialog)
        val area = TextArea("")
        val error = Label("", Styles.outlineLabel)
        val width = menuWidth(620f)
        val height = min(420f, Core.graphics.height * 0.48f / Scl.scl(1f))
        val message = bundle("pridelasers.advanced.message", "Edit unit policies, shield policies and custom flags as JSON.")

        area.setOnlyFontChars(false)
        area.text = PrideSettings.editText()
        error.setColor(Color.scarlet)

        dialog.cont.add(message).left().wrap().width(width).padBottom(8f).row()
        dialog.cont.add(area).size(width, height).left().row()
        dialog.cont.add(error).left().wrap().width(width).padTop(6f).row()

        dialog.buttons.button(bundle("cancel", "Cancel"), Styles.flatt, dialog::hide).size(150f, 50f)
        dialog.buttons.button(bundle("pridelasers.apply", "Apply"), Styles.flatt){
            try {
                PrideSettings.saveAdvanced(area.text)
            }catch(e: IllegalArgumentException){
                error.setText(e.message?.take(240) ?: bundle("pridelasers.invalid", "Invalid JSON settings."))
                return@button
            }

            onApplied.run()
            dialog.hide()
        }.size(150f, 50f)

        dialog.closeOnBack()
        dialog.show()
    }

    private fun flagLabel(): String {
        val title = PridePalettes.selected()?.title
            ?: bundle("pridelasers.flag.random", "Random per shot")

        return "${bundle("pridelasers.flag.title", "Pride Flag")}: $title"
    }

    private fun menuWidth(max: Float): Float = min(max, Core.graphics.width / 1.2f / Scl.scl(1f))

    private fun bundle(key: String, fallback: String): String = Core.bundle.get(key, fallback)
}
