package dev.kroma.open

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** The launcher icons: one activity-alias each in the manifest, exactly one of them on. Ids are the palettes' ([Look.palettes]). */
object AppIcon {
    class Item(val id: String, val alias: String, val res: Int)
    val all = listOf(Item("kroma", "MainActivity", R.mipmap.ic_launcher), Item("ice", "IconIce", R.mipmap.ic_launcher_ice),
        Item("e", "IconE", R.mipmap.ic_launcher_e), Item("d", "IconD", R.mipmap.ic_launcher_d))
    private fun name(c: Context, i: Item) = ComponentName(c.packageName, HomeActivity::class.java.name.substringBeforeLast('.') + "." + i.alias)
    /** the one that is on; the first is on in the manifest, the others off */
    fun now(c: Context) = all.drop(1).firstOrNull { c.packageManager.getComponentEnabledSetting(name(c, it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED } ?: all[0]
    /** the new one on before the old ones go off, so the app is never without an entry in the launcher */
    fun set(c: Context, i: Item) {
        val pm = c.packageManager
        pm.setComponentEnabledSetting(name(c, i), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (o in all) if (o !== i) pm.setComponentEnabledSetting(name(c, o), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
    /** set before the screen is made again for a new colour or light mode: the window comes back on the new screen */
    @Volatile var reopen = false
}

/** Settings > Theme: the app's icon, the accent colour, light mode */
internal fun MainActivity.themeDialog() {
    var dlg: AlertDialog? = null
    fun again() { AppIcon.reopen = true; dlg?.dismiss(); recreate() }
    fun cells(views: List<View>) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL
        views.forEachIndexed { i, v -> addView(LinearLayout(context).apply { gravity = Gravity.CENTER; addView(v) },
            LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) marginStart = px(6) }) } }
    fun ring(on: Boolean, shape: Int) = GradientDrawable().apply { this.shape = shape; if (shape == GradientDrawable.RECTANGLE) cornerRadius = px(18).toFloat()
        setColor(Color.TRANSPARENT); setStroke(px(2) + 1, if (on) ACCENT else Color.TRANSPARENT) }

    val now = AppIcon.now(this)
    val icons = cells(AppIcon.all.map { i -> ImageView(this).apply {
        setImageDrawable(getDrawable(i.res)); setPadding(px(6), px(6), px(6), px(6)); background = ring(i === now, GradientDrawable.RECTANGLE)
        layoutParams = LinearLayout.LayoutParams(px(64), px(64)); isSelected = i === now
        contentDescription = tr(R.string.theme_icon) + " " + Look.palettes.first { it.id == i.id }.label
        setOnClickListener { if (!running && i !== now) {
            // the system may close the task the old entry started; pictures only in the session's list would go with it
            val unsaved = !Pictures.kept(this@themeDialog) && synchronized(pending) { pending.isNotEmpty() }
            AlertDialog.Builder(this@themeDialog).setMessage(tr(R.string.theme_icon_ask) + if (unsaved) "\n\n" + tr(R.string.not_saved_yet) else "")
                .setPositiveButton(tr(R.string.theme_icon_go)) { _, _ -> if (!running) { dlg?.dismiss(); Logs.add("app icon ${i.id}")
                    runCatching { AppIcon.set(this@themeDialog, i) }.onFailure { Logs.add("app icon: ${it.message}") } } }
                .setNegativeButton(tr(R.string.cancel), null).show() } } } })
    val colours = cells(Look.palettes.map { p -> ImageView(this).apply {
        val on = p == Look.palette
        setImageDrawable(GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (Look.light) p.light else p.dark); setSize(px(36), px(36)) })
        setPadding(px(6), px(6), px(6), px(6)); background = ring(on, GradientDrawable.OVAL)
        layoutParams = LinearLayout.LayoutParams(px(48), px(48)); isSelected = on
        contentDescription = tr(R.string.theme_accent) + " " + p.label
        setOnClickListener { if (!running && !on) { Look.setPalette(this@themeDialog, p.id); Logs.add("palette ${p.id}"); again() } } } })
    val light = toggle(tr(R.string.opt_light), Look.light) { want ->
        if (running) Look.light else { Look.set(this, want); Logs.add("light look $want"); again(); want } }

    dlg = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(column(text(tr(R.string.theme), 20f, true),
        note(tr(R.string.theme_icon)), icons, note(tr(R.string.theme_accent)), colours, light.view).apply { setBackgroundColor(BG) }) })
        .setPositiveButton("OK", null).show()
    dlg?.window?.setBackgroundDrawable(round(BG, 20))
    dlg?.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(ACCENT)
}
