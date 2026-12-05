package com.mizan.os

import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class AppDrawerDialog(
    private val ctx: Context,
    private val theme: MizanTheme,
    private val onDialUpdated: () -> Unit
) : Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {

    private var allApps: List<AppEntry> = emptyList()
    private var filteredApps: List<AppEntry> = emptyList()
    private lateinit var gridView: GridView
    private lateinit var adapter: DrawerAdapter

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        allApps = AppLauncherHelper.getInstalledApps(ctx, forceRefresh = true)
        filteredApps = allApps
        buildUi()
    }

    private fun buildUi() {
        val d = ctx.resources.displayMetrics.density
        val bgCol = if (theme.isLight) Color.argb(248, 242, 239, 233) else Color.argb(245, 5, 8, 13)
        val txtCol = theme.textColor

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgCol)
            setPadding((12 * d).toInt(), (14 * d).toInt(), (6 * d).toInt(), (12 * d).toInt())
        }

        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, (6 * d).toInt(), (10 * d).toInt())
        }

        val searchBox = EditText(ctx).apply {
            hint = "Search apps..."
            setHintTextColor(theme.subtleTextColor)
            setTextColor(txtCol)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            isSingleLine = true
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 18 * d
                setColor(Color.argb(30, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)))
                setStroke((1.2f * d).toInt(), theme.primaryColor)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val q = s?.toString()?.trim()?.lowercase() ?: ""
                    filteredApps = if (q.isEmpty()) allApps else allApps.filter { it.label.lowercase().contains(q) }
                    adapter.notifyDataSetChanged()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }

        val closeBtn = TextView(ctx).apply {
            text = "✕"
            textSize = 18f
            setTextColor(theme.primaryColor)
            gravity = Gravity.CENTER
            setPadding((12 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
            setOnClickListener { dismiss() }
        }

        topBar.addView(searchBox)
        topBar.addView(closeBtn)
        root.addView(topBar)

        val contentRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        adapter = DrawerAdapter(d)
        gridView = GridView(ctx).apply {
            numColumns = 4
            verticalSpacing = (14 * d).toInt()
            horizontalSpacing = (6 * d).toInt()
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            this.adapter = this@AppDrawerDialog.adapter
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setOnItemClickListener { _, _, position, _ ->
                val app = filteredApps.getOrNull(position) ?: return@setOnItemClickListener
                AppLauncherHelper.launchPackage(ctx, app.packageName)
                dismiss()
            }
            setOnItemLongClickListener { _, _, position, _ ->
                val app = filteredApps.getOrNull(position) ?: return@setOnItemLongClickListener true
                showPinToDialDialog(app)
                true
            }
        }

        val azCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams((22 * d).toInt(), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        val letters = listOf("A","B","C","D","E","F","G","H","I","J","K","L","M","N","O","P","Q","R","S","T","U","V","W","X","Y","Z")
        for (ch in letters) {
            val tv = TextView(ctx).apply {
                text = ch
                textSize = 10f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(theme.primaryColor)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
                setOnClickListener {
                    val idx = filteredApps.indexOfFirst { it.label.uppercase().startsWith(ch) }
                    if (idx >= 0) gridView.smoothScrollToPosition(idx)
                }
            }
            azCol.addView(tv)
        }

        contentRow.addView(gridView)
        contentRow.addView(azCol)
        root.addView(contentRow)

        val hint = TextView(ctx).apply {
            text = "Long-press any app to pin it to the rotary dial"
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(theme.subtleTextColor)
            gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, 0)
        }
        root.addView(hint)

        setContentView(root)
    }

    private fun showPinToDialDialog(app: AppEntry) {
        val slots = AppLauncherHelper.getDialSlots(ctx)
        val items = slots.mapIndexed { idx, s -> "Slot ${idx + 1}: ${s.label}" }.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle("Pin ${app.label} to Dial")
            .setItems(items) { _, which ->
                AppLauncherHelper.setDialSlot(ctx, which, app.label, app.packageName)
                onDialUpdated()
                Toast.makeText(ctx, "Pinned ${app.label} to Slot ${which + 1}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private inner class DrawerAdapter(private val d: Float) : BaseAdapter() {
        override fun getCount(): Int = filteredApps.size
        override fun getItem(position: Int): Any = filteredApps[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val app = filteredApps[position]
            val container = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding((2 * d).toInt(), (4 * d).toInt(), (2 * d).toInt(), (4 * d).toInt())
            }

            val ringSize = (58 * d).toInt()
            val ringFrame = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ringSize, ringSize)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(38, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)))
                    setStroke((1.8f * d).toInt(), theme.primaryColor)
                }
            }

            val iv = ImageView(ctx).apply {
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                val iconPad = (11 * d).toInt()
                setPadding(iconPad, iconPad, iconPad, iconPad)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            ringFrame.addView(iv)

            val label = TextView(ctx).apply {
                text = app.label.uppercase()
                textSize = 10f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(theme.textColor)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, (5 * d).toInt(), 0, 0)
            }

            container.addView(ringFrame)
            container.addView(label)
            return container
        }
    }
}
