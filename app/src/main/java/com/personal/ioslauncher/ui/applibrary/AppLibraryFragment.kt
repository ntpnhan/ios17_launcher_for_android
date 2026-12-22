package com.personal.ioslauncher.ui.applibrary

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.personal.ioslauncher.IOSLauncherApp
import com.personal.ioslauncher.R
import com.personal.ioslauncher.data.model.AppCategory
import com.personal.ioslauncher.data.model.AppInfo
import com.personal.ioslauncher.ui.home.LauncherActivity
import com.personal.ioslauncher.util.SearchNormalizer

class AppLibraryFragment : Fragment() {

    private var showCategories = true
    private var currentQuery = ""
    private var contentContainer: LinearLayout? = null
    private var tabCategories: TextView? = null
    private var tabAZ: TextView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0x991C1C1E.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(8))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val searchBox = EditText(ctx).apply {
            hint = "Thư viện ứng dụng"
            setTextColor(Color.WHITE)
            setHintTextColor(0xBBFFFFFF.toInt())
            textSize = 15f
            isSingleLine = true
            maxLines = 1
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_spotlight_input)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        root.addView(searchBox)

        // Segmented toggle: Thư mục nhóm | Danh sách A–Z
        val toggleRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.bg_spotlight_input)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        tabCategories = TextView(ctx).apply {
            text = getString(R.string.app_library_categories)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(7))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                showCategories = true
                updateTabs()
                renderContent()
            }
        }
        tabAZ = TextView(ctx).apply {
            text = getString(R.string.app_library_az)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(7))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                showCategories = false
                updateTabs()
                renderContent()
            }
        }
        toggleRow.addView(tabCategories)
        toggleRow.addView(tabAZ)
        root.addView(toggleRow)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        contentContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
        scroll.addView(contentContainer)
        root.addView(scroll)

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentQuery = s?.toString().orEmpty()
                renderContent()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        updateTabs()
        return root
    }

    override fun onResume() {
        super.onResume()
        renderContent()
    }

    fun refreshContent() {
        if (isAdded && contentContainer != null) {
            renderContent()
        }
    }

    private fun updateTabs() {
        val activeBg = 0x66FFFFFF
        tabCategories?.apply {
            setBackgroundColor(if (showCategories) activeBg else Color.TRANSPARENT)
            setTextColor(Color.WHITE)
        }
        tabAZ?.apply {
            setBackgroundColor(if (!showCategories) activeBg else Color.TRANSPARENT)
            setTextColor(Color.WHITE)
        }
    }

    private fun renderContent() {
        val ctx = context ?: return
        val container = contentContainer ?: return
        val app = ctx.applicationContext as IOSLauncherApp
        val repo = app.appRepository
        val iconCache = app.iconCacheManager
        val host = activity as? LauncherActivity

        container.removeAllViews()
        val apps = repo.getVisibleCachedApps()
            .filter { SearchNormalizer.matches(it.label, it.packageName, currentQuery) }

        if (apps.isEmpty()) {
            container.addView(TextView(ctx).apply {
                text = getString(R.string.spotlight_no_results)
                setTextColor(0xBBFFFFFF.toInt())
                gravity = Gravity.CENTER
                setPadding(0, dp(40), 0, 0)
            })
            return
        }

        if (showCategories && currentQuery.isBlank()) {
            val grouped = apps.groupBy { it.category }
                .entries
                .sortedBy { it.key.sortOrder }

            val grid = GridLayout(ctx).apply {
                columnCount = 2
                alignmentMode = GridLayout.ALIGN_BOUNDS
            }
            val cardWidth = ((resources.displayMetrics.widthPixels - dp(44)) / 2).coerceAtLeast(dp(140))

            for ((category, categoryApps) in grouped) {
                val cardWrapper = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = cardWidth
                        setMargins(dp(4), dp(6), dp(4), dp(10))
                    }
                }
                val cardBox = GridLayout(ctx).apply {
                    columnCount = 2
                    rowCount = 2
                    setBackgroundResource(R.drawable.bg_category_card)
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        cardWidth - dp(8)
                    )
                }

                val cellSize = ((cardWidth - dp(36)) / 2).coerceAtLeast(dp(44))
                val top3 = categoryApps.take(3)
                for (a in top3) {
                    val iv = ImageView(ctx).apply {
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = cellSize
                            height = cellSize
                            setMargins(dp(3), dp(3), dp(3), dp(3))
                        }
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageBitmap(iconCache.getIcon(a, repo, cellSize))
                        setOnClickListener { host?.launchApp(a) }
                    }
                    cardBox.addView(iv)
                }

                if (categoryApps.size > 3) {
                    val miniBox = GridLayout(ctx).apply {
                        columnCount = 2
                        rowCount = 2
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = cellSize
                            height = cellSize
                            setMargins(dp(3), dp(3), dp(3), dp(3))
                        }
                        setOnClickListener { showCategoryDialog(category, categoryApps) }
                    }
                    val miniSz = (cellSize / 2 - dp(3)).coerceAtLeast(dp(16))
                    for (a in categoryApps.drop(3).take(4)) {
                        val miniIv = ImageView(ctx).apply {
                            layoutParams = GridLayout.LayoutParams().apply {
                                width = miniSz
                                height = miniSz
                                setMargins(dp(1), dp(1), dp(1), dp(1))
                            }
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageBitmap(iconCache.getIcon(a, repo, miniSz * 2))
                        }
                        miniBox.addView(miniIv)
                    }
                    cardBox.addView(miniBox)
                }

                cardBox.setOnClickListener { showCategoryDialog(category, categoryApps) }
                val label = TextView(ctx).apply {
                    text = category.displayName
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, 0)
                }
                cardWrapper.addView(cardBox)
                cardWrapper.addView(label)
                grid.addView(cardWrapper)
            }
            container.addView(grid)
        } else {
            // Alphabetical A-Z list
            val sorted = apps.sortedBy { SearchNormalizer.normalize(it.label) }
            val byLetter = sorted.groupBy { appInfo ->
                val norm = SearchNormalizer.normalize(appInfo.label)
                val first = norm.firstOrNull()?.uppercaseChar() ?: '#'
                if (first in 'A'..'Z') first.toString() else "#"
            }.toSortedMap()

            val iconSz = dp(42)
            for ((letter, groupApps) in byLetter) {
                container.addView(TextView(ctx).apply {
                    text = letter
                    setTextColor(0xAAFFFFFF.toInt())
                    textSize = 13f
                    setPadding(dp(8), dp(10), dp(8), dp(4))
                })
                for (a in groupApps) {
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(8), dp(7), dp(8), dp(7))
                        setOnClickListener { host?.launchApp(a) }
                        setOnLongClickListener {
                            host?.showAppQuickActions(a, it)
                            true
                        }
                    }
                    val iv = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(iconSz, iconSz).apply {
                            marginEnd = dp(12)
                        }
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        setImageBitmap(iconCache.getIcon(a, repo, iconSz))
                    }
                    val tv = TextView(ctx).apply {
                        text = a.label
                        setTextColor(Color.WHITE)
                        textSize = 15f
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    row.addView(iv)
                    row.addView(tv)
                    container.addView(row)
                }
            }
        }
    }

    private fun showCategoryDialog(category: AppCategory, apps: List<AppInfo>) {
        val ctx = context ?: return
        val app = ctx.applicationContext as IOSLauncherApp
        val repo = app.appRepository
        val iconCache = app.iconCacheManager
        val host = activity as? LauncherActivity

        val dialog = Dialog(ctx).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_folder_dialog)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            minimumWidth = dp(300)
        }
        root.addView(TextView(ctx).apply {
            text = category.displayName
            textSize = 20f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(14))
        })
        val scroll = ScrollView(ctx)
        val grid = GridLayout(ctx).apply { columnCount = 3 }
        val iconSz = dp(58)
        for (a in apps) {
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(8), dp(8), dp(8), dp(10))
                layoutParams = GridLayout.LayoutParams().apply { width = dp(86) }
            }
            val iv = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(iconSz, iconSz)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageBitmap(iconCache.getIcon(a, repo, iconSz))
            }
            val tv = TextView(ctx).apply {
                text = a.label
                textSize = 12f
                setTextColor(Color.WHITE)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            }
            cell.addView(iv)
            cell.addView(tv)
            cell.setOnClickListener {
                dialog.dismiss()
                host?.launchApp(a)
            }
            cell.setOnLongClickListener {
                dialog.dismiss()
                host?.showAppQuickActions(a, it)
                true
            }
            grid.addView(cell)
        }
        scroll.addView(grid)
        root.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            (resources.displayMetrics.heightPixels * 0.55f).toInt()
        ))
        dialog.setContentView(root)
        dialog.show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
