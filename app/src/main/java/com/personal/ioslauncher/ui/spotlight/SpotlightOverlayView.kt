package com.personal.ioslauncher.ui.spotlight

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.data.repo.AppRepository
import com.personal.ioslauncher.data.repo.SettingsStore
import com.personal.ioslauncher.icons.IconCacheManager
import com.personal.ioslauncher.util.SearchNormalizer

class SpotlightOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var onLaunchApp: ((AppInfo) -> Unit)? = null
    var onClose: (() -> Unit)? = null

    private var appRepository: AppRepository? = null
    private var settingsStore: SettingsStore? = null
    private var iconCache: IconCacheManager? = null

    private val searchInput: EditText
    private val headerLabel: TextView
    private val resultsGrid: GridLayout
    private val emptyLabel: TextView

    init {
        setBackgroundColor(0xD91C1C1E.toInt())
        isClickable = true
        isFocusable = true
        visibility = View.GONE

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(16))
        }

        // Top row: search input + Cancel button
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        searchInput = EditText(context).apply {
            hint = context.getString(R.string.spotlight_hint)
            setTextColor(Color.WHITE)
            setHintTextColor(0xAAFFFFFF.toInt())
            textSize = 16f
            singleLine(this)
            setBackgroundResource(R.drawable.bg_spotlight_input)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        val cancelBtn = TextView(context).apply {
            text = context.getString(R.string.cancel)
            setTextColor(0xFF0A84FF.toInt())
            textSize = 16f
            setPadding(dp(12), dp(8), dp(4), dp(8))
            setOnClickListener { hide() }
        }

        topRow.addView(searchInput)
        topRow.addView(cancelBtn)
        container.addView(topRow)

        headerLabel = TextView(context).apply {
            text = context.getString(R.string.spotlight_suggested)
            setTextColor(0xBBFFFFFF.toInt())
            textSize = 13f
            setPadding(dp(4), dp(18), dp(4), dp(10))
        }
        container.addView(headerLabel)

        resultsGrid = GridLayout(context).apply {
            columnCount = 4
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        emptyLabel = TextView(context).apply {
            text = context.getString(R.string.spotlight_no_results)
            setTextColor(0xAAFFFFFF.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(32), 0, 0)
            visibility = View.GONE
        }

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(resultsGrid)
                addView(emptyLabel)
            })
        }
        container.addView(scroll)

        addView(container, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderResults(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun singleLine(edit: EditText) {
        edit.maxLines = 1
        edit.isSingleLine = true
    }

    fun attach(
        appRepository: AppRepository,
        settingsStore: SettingsStore,
        iconCache: IconCacheManager
    ) {
        this.appRepository = appRepository
        this.settingsStore = settingsStore
        this.iconCache = iconCache
    }

    fun show() {
        visibility = View.VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(160).start()
        searchInput.setText("")
        renderResults("")
        searchInput.requestFocus()
        postDelayed({
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
        }, 80)
    }

    fun hide() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(searchInput.windowToken, 0)
        animate().alpha(0f).setDuration(140).withEndAction {
            visibility = View.GONE
            onClose?.invoke()
        }.start()
    }

    fun isShowing(): Boolean = visibility == View.VISIBLE

    private fun renderResults(query: String) {
        val repo = appRepository ?: return
        val store = settingsStore ?: return
        val cache = iconCache ?: return

        resultsGrid.removeAllViews()
        val allApps = repo.getVisibleCachedApps()
        val trimmed = query.trim()

        val appsToShow: List<AppInfo> = if (trimmed.isEmpty()) {
            headerLabel.text = context.getString(R.string.spotlight_suggested)
            val recent = store.getRecentApps().mapNotNull { repo.getApp(it) }
                .filter { it in allApps }
            (recent + allApps).distinctBy { it.componentKey }.take(8)
        } else {
            headerLabel.text = "Ứng dụng"
            allApps.filter { SearchNormalizer.matches(it.label, it.packageName, trimmed) }
                .take(24)
        }

        if (appsToShow.isEmpty()) {
            emptyLabel.visibility = View.VISIBLE
            return
        }
        emptyLabel.visibility = View.GONE

        val screenWidth = resources.displayMetrics.widthPixels - dp(32)
        val cellWidth = (screenWidth / 4).coerceAtLeast(dp(64))
        val iconSize = dp(56)

        for (app in appsToShow) {
            val cell = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(8), dp(4), dp(12))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellWidth
                }
            }
            val iv = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(cache.getIcon(app, repo, iconSize))
            }
            val tv = TextView(context).apply {
                text = app.label
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(4), 0, 0)
            }
            cell.addView(iv)
            cell.addView(tv)
            cell.setOnClickListener {
                hide()
                onLaunchApp?.invoke(app)
            }
            resultsGrid.addView(cell)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
