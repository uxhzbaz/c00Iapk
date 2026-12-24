package com.example.c001apk.ui.collection

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.c001apk.R
import com.example.c001apk.ui.base.BasePagerFragment
import com.example.c001apk.ui.history.HistoryActivity
import com.example.c001apk.util.IntentUtil
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CollectionFragment : BasePagerFragment() {

    private val id by lazy { arguments?.getString("id") }
    private val title by lazy { arguments?.getString("title").orEmpty() }

    companion object {
        @JvmStatic
        fun newInstance(id: String?, title: String) =
            CollectionFragment().apply {
                arguments = Bundle().apply {
                    putString("id", id)
                    putString("title", title)
                }
            }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initBar()
    }

    override fun getFragment(position: Int): Fragment =
        CollectionContentFragment.newInstance(
            if (id.isNullOrEmpty()) "/v6/collection/list"
            else "/v6/collection/itemList",
            id
        )


    override fun initTabList() {
        binding.tabLayout.isVisible = false
        tabList = listOf("")
    }

    override fun initBar() {
        super.initBar()
        binding.collapsingToolbar.isTitleEnabled = false
        binding.toolBar.title = title.ifEmpty { "我的收藏单" }

        // 收藏单根页保留「本地收藏」入口（我的页九宫格首格已让位给「我的装备」）
        if (id.isNullOrEmpty()) {
            binding.toolBar.inflateMenu(R.menu.collection_local_menu)
            binding.toolBar.setOnMenuItemClickListener {
                if (it.itemId == R.id.localFavorite) {
                    IntentUtil.startActivity<HistoryActivity>(requireContext()) {
                        putExtra("type", "favorite")
                    }
                    true
                } else false
            }
        }
    }

    override fun onBackClick() {
        if (id.isNullOrEmpty())
            activity?.finish()
        else
            activity?.supportFragmentManager?.popBackStack()
    }

}