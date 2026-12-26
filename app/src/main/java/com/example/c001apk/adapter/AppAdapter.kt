package com.example.c001apk.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.widget.PopupMenu
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import androidx.databinding.ViewDataBinding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.example.c001apk.BR
import com.example.c001apk.R
import com.example.c001apk.databinding.ItemCollectionListItemBinding
import com.example.c001apk.databinding.ItemFeedReplyBinding
import com.example.c001apk.databinding.ItemHomeFeedBinding
import com.example.c001apk.databinding.ItemHomeFeedRefreshCardBinding
import com.example.c001apk.databinding.ItemHomeIconLinkGridCardBinding
import com.example.c001apk.databinding.ItemHomeIconMiniScrollCardBinding
import com.example.c001apk.databinding.ItemHomeImageCarouselCardBinding
import com.example.c001apk.databinding.ItemHomeImageSquareScrollCardBinding
import com.example.c001apk.databinding.ItemHomeImageTextScrollCardBinding
import com.example.c001apk.databinding.ItemProductConfigListBinding
import com.example.c001apk.databinding.ItemProductListCardBinding
import com.example.c001apk.databinding.ItemRecentHistoryBinding
import com.example.c001apk.databinding.ItemSearchApkBinding
import com.example.c001apk.databinding.ItemSearchTopicBinding
import com.example.c001apk.databinding.ItemSearchUserBinding
import com.example.c001apk.databinding.ItemUserNodeRatingBinding
import com.example.c001apk.logic.model.HomeFeedResponse
import com.example.c001apk.logic.model.Like
import com.example.c001apk.util.DateUtils
import com.example.c001apk.util.ImageUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.dp
import com.example.c001apk.view.LinearItemDecoration1
import com.google.android.material.color.MaterialColors

class AppAdapter(
    private val listener: ItemListener
) : BaseAdapter<ViewDataBinding>() {

    class FeedViewHolder(val binding: ItemHomeFeedBinding, val listener: ItemListener) :
        BaseViewHolder<ViewDataBinding>(binding) {
        var entityType: String = ""
        var id: String = ""
        var uid: String = ""

        init {
            binding.expand.setOnClickListener {
                PopupMenu(it.context, it).apply {
                    menuInflater.inflate(R.menu.feed_reply_menu, menu).apply {
                        menu.findItem(R.id.copy)?.isVisible = false
                        menu.findItem(R.id.delete)?.isVisible = PrefManager.uid == uid
                        menu.findItem(R.id.show)?.isVisible = false
                        menu.findItem(R.id.replyDetail)?.isVisible = false
                        menu.findItem(R.id.editFeed)?.isVisible =
                            PrefManager.uid == uid && entityType == "feed"
                        menu.findItem(R.id.report)?.isVisible = PrefManager.isLogin
                    }
                    setOnMenuItemClickListener(
                        PopClickListener(
                            listener,
                            it.context,
                            entityType,
                            id,
                            uid,
                            bindingAdapterPosition
                        )
                    )
                    show()
                }
            }
        }

        override fun bind(data: HomeFeedResponse.Data) {
            entityType = data.entityType
            id = data.id ?: ""
            uid = data.uid ?: ""

            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
            binding.setVariable(
                BR.likeData,
                Like(
                    data.likenum ?: "0",
                    data.userAction?.like ?: 0
                )
            )

            val lp = ConstraintLayout.LayoutParams(0, ConstraintLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(if (data.infoHtml.isNullOrEmpty()) 10.dp else 5.dp, 0, 0, 0)
            lp.topToBottom = binding.uname.id
            lp.startToEnd = binding.from.id
            lp.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            binding.device.layoutParams = lp
        }
    }

    class ImageCarouselCardViewHolder(
        val binding: ItemHomeImageCarouselCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            data.entities?.let {
                var currentPosition = 0
                binding.viewPager.adapter = ImageCarouselCardAdapter(listener).also { adapter ->
                    adapter.submitList(it)
                }
                binding.viewPager.registerOnPageChangeCallback(object :
                    ViewPager2.OnPageChangeCallback() {
                    override fun onPageSelected(position: Int) {
                        currentPosition = position
                    }

                    override fun onPageScrollStateChanged(state: Int) {
                        if (state == ViewPager2.SCROLL_STATE_IDLE) {
                            if (currentPosition == 0) {
                                binding.viewPager.setCurrentItem(it.size - 2, false)
                            } else if (currentPosition == it.size - 1) {
                                binding.viewPager.setCurrentItem(1, false)
                            }
                        }
                    }
                })
                binding.viewPager.setCurrentItem(1, false)
            }
        }
    }

    class IconLinkGridCardViewHolder(
        val binding: ItemHomeIconLinkGridCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            data.entities?.let {
                val dataList: MutableList<List<HomeFeedResponse.Entities>> = ArrayList()
                val page = it.size / 5
                for (index in 0..<page) {
                    dataList.add(it.subList(index * 5, (index + 1) * 5))
                }
                binding.viewPager.adapter = IconLinkGridCardAdapter(dataList, listener)
                if (page < 2) binding.indicator.isVisible = false
                else {
                    binding.indicator.isVisible = true
                    binding.indicator.setViewPager(binding.viewPager)
                }
            }
        }
    }

    class ImageTextScrollCardViewHolder(
        val binding: ItemHomeImageTextScrollCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            if (!data.entities.isNullOrEmpty()) {
                binding.title.text = data.title
                binding.title.setPadding(10.dp, 10.dp, 10.dp, 0)
                binding.recyclerView.apply {
                    adapter = ImageTextScrollCardAdapter(listener).also {
                        it.submitList(data.entities)
                    }
                    layoutManager = LinearLayoutManager(itemView.context).also {
                        it.orientation = LinearLayoutManager.HORIZONTAL
                    }
                    if (itemDecorationCount == 0)
                        addItemDecoration(LinearItemDecoration1(10.dp))
                }
            }
        }

    }

    class IconMiniScrollCardViewHolder(
        val binding: ItemHomeIconMiniScrollCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            if (!data.entities.isNullOrEmpty()) {
                binding.recyclerView.apply {
                    adapter = IconMiniScrollCardAdapter(listener).also {
                        it.submitList(data.entities)
                    }
                    layoutManager = LinearLayoutManager(itemView.context).also {
                        it.orientation = LinearLayoutManager.HORIZONTAL
                    }
                    if (itemDecorationCount == 0)
                        addItemDecoration(LinearItemDecoration1(10.dp))
                }
            }
        }
    }

    class RefreshCardViewHolder(val binding: ItemHomeFeedRefreshCardBinding) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.textView.text = data.title
        }
    }

    class ImageSquareScrollCardViewHolder(
        val binding: ItemHomeImageSquareScrollCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            data.entities?.let { entities ->
                binding.recyclerView.apply {
                    adapter = ImageSquareScrollCardAdapter(listener).also {
                        it.submitList(entities)
                    }
                    layoutManager = LinearLayoutManager(itemView.context).also {
                        it.orientation = LinearLayoutManager.HORIZONTAL
                    }
                    if (itemDecorationCount == 0)
                        addItemDecoration(LinearItemDecoration1(10.dp))
                }
            }
        }
    }

    class UserViewHolder(val binding: ItemSearchUserBinding, val listener: ItemListener) :
        BaseViewHolder<ViewDataBinding>(binding) {
        @SuppressLint("SetTextI18n")
        override fun bind(data: HomeFeedResponse.Data) {

            binding.setVariable(BR.listener, listener)

            if (data.userInfo != null && data.fUserInfo != null) {
                binding.uid = data.userInfo.uid
                binding.uname.text = data.userInfo.username
                binding.follow.text = "${data.userInfo.follow}关注"
                binding.fans.text = "${data.userInfo.fans}粉丝"
                binding.act.text = DateUtils.fromToday(data.userInfo.logintime) + "活跃"
                ImageUtil.showIMG(binding.avatar, data.userInfo.userAvatar)
            } else if (data.userInfo == null && data.fUserInfo != null) {
                binding.uid = data.fUserInfo.uid
                binding.uname.text = data.fUserInfo.username
                binding.follow.text = "${data.fUserInfo.follow}关注"
                binding.fans.text = "${data.fUserInfo.fans}粉丝"
                binding.act.text = DateUtils.fromToday(data.fUserInfo.logintime) + "活跃"
                ImageUtil.showIMG(binding.avatar, data.fUserInfo.userAvatar)
            } else {
                binding.uid = data.uid
                binding.uname.text = data.username
                binding.follow.text = "${data.follow}关注"
                binding.fans.text = "${data.fans}粉丝"
                binding.act.text = DateUtils.fromToday(data.logintime ?: 0L) + "活跃"
                binding.isFollow = data.isFollow ?: 0
                if (data.isFollow == 1) {
                    binding.followBtn.text = "已关注"
                    binding.followBtn.setTextColor(itemView.context.getColor(android.R.color.darker_gray))
                } else {
                    binding.followBtn.text = "关注"
                    binding.followBtn.setTextColor(
                        MaterialColors.getColor(
                            itemView.context,
                            com.google.android.material.R.attr.colorPrimary,
                            0
                        )
                    )
                }
                binding.followBtn.isVisible = PrefManager.isLogin
                ImageUtil.showIMG(binding.avatar, data.userAvatar)
            }

        }
    }

    class TopicProductViewHolder(val binding: ItemSearchTopicBinding, val listener: ItemListener) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            if (data.description == "home") {
                binding.parent.setCardBackgroundColor(
                    MaterialColors.getColor(
                        itemView.context,
                        android.R.attr.windowBackground,
                        0
                    )
                )
            } else {
                binding.parent.setCardBackgroundColor(
                    itemView.context.getColor(R.color.home_card_background_color)
                )
            }
            val hot = data.hotNumTxt.orEmpty()
            val comment =
                if (data.entityType == "topic") data.commentnumTxt.orEmpty()
                else data.feedCommentNumTxt.orEmpty()
            binding.hotNum.isVisible = hot.isNotEmpty()
            binding.hotNum.text = if (hot.isEmpty()) "" else "${hot}热度"
            binding.commentNum.isVisible = comment.isNotEmpty()
            binding.commentNum.text = if (comment.isEmpty()) "" else "${comment}讨论"

            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
        }
    }

    class AppViewHolder(val binding: ItemSearchApkBinding, val listener: ItemListener) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
        }
    }

    class CollectionViewHolder(
        val binding: ItemCollectionListItemBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
        }
    }

    class RecentHistoryViewHolder(
        val binding: ItemRecentHistoryBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
            binding.fans.text =
                if (data.targetType == "user")
                    "${data.fansNum}粉丝"
                else
                    "${data.commentNum}讨论"
        }
    }

    class FeedReplyViewHolder(val binding: ItemFeedReplyBinding, val listener: ItemListener) :
        BaseViewHolder<ViewDataBinding>(binding) {
        var entityType: String = ""
        var id: String = ""
        var uid: String = ""

        init {
            binding.expand.setOnClickListener {
                PopupMenu(it.context, it).apply {
                    menuInflater.inflate(R.menu.feed_reply_menu, menu).apply {
                        menu.findItem(R.id.copy)?.isVisible = false
                        menu.findItem(R.id.delete)?.isVisible = PrefManager.uid == uid
                        menu.findItem(R.id.show)?.isVisible = false
                        menu.findItem(R.id.replyDetail)?.isVisible = false
                        menu.findItem(R.id.report)?.isVisible = PrefManager.isLogin
                    }
                    setOnMenuItemClickListener(
                        PopClickListener(
                            listener,
                            it.context,
                            entityType,
                            id,
                            uid,
                            bindingAdapterPosition
                        )
                    )
                    show()
                }
            }
        }

        override fun bind(data: HomeFeedResponse.Data) {
            entityType = data.entityType
            id = data.id ?: ""
            uid = data.uid ?: ""

            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
            binding.setVariable(
                BR.likeData,
                Like(
                    data.likenum ?: "0",
                    data.userAction?.like ?: 0
                )
            )
        }
    }

    class ProductConfigListViewHolder(
        val binding: ItemProductConfigListBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {

        @SuppressLint("SetTextI18n")
        override fun bind(data: HomeFeedResponse.Data) {
            binding.title.text = data.title
            binding.subTitle.isVisible = !data.subTitle.isNullOrEmpty()
            binding.subTitle.text = data.subTitle ?: ""
            binding.subTitle.setOnClickListener {
                listener.onOpenLink(it, data.url, data.title)
            }

            binding.rowsLayout.removeAllViews()
            val context = binding.root.context
            data.configRows?.forEach { row ->
                val rowLayout = LinearLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 6.dp, 0, 6.dp)
                }
                val title = android.widget.TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    textSize = 14f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    text = row.title
                }
                val price = android.widget.TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    textSize = 14f
                    setTextColor(
                        MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimary, 0)
                    )
                    text = row.price?.let { "¥$it" }.orEmpty()
                }
                val params = android.widget.TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = 12.dp }
                    setBackgroundResource(R.drawable.shape_outline_btn)
                    setPadding(12.dp, 3.dp, 12.dp, 3.dp)
                    textSize = 12f
                    text = "参数"
                    setOnClickListener {
                        listener.onOpenLink(it, row.url, row.title)
                    }
                }
                rowLayout.addView(title)
                rowLayout.addView(price)
                rowLayout.addView(params)
                binding.rowsLayout.addView(rowLayout)
            }
        }
    }

    class ProductListCardViewHolder(
        val binding: ItemProductListCardBinding,
        val listener: ItemListener
    ) :
        BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.title.text = data.title
            binding.header.setOnClickListener {
                listener.onOpenLink(it, data.url, data.title)
            }
            binding.recyclerView.apply {
                isNestedScrollingEnabled = false
                layoutManager = LinearLayoutManager(context).also {
                    it.orientation = LinearLayoutManager.HORIZONTAL
                }
                adapter = ProductSelectAdapter(listener).also {
                    it.submitList(data.entities.orEmpty())
                }
                if (itemDecorationCount == 0)
                    addItemDecoration(LinearItemDecoration1(5.dp))
            }
        }
    }

    class NodeRatingViewHolder(
        val binding: ItemUserNodeRatingBinding,
        val listener: ItemListener
    ) : BaseViewHolder<ViewDataBinding>(binding) {
        override fun bind(data: HomeFeedResponse.Data) {
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): BaseViewHolder<ViewDataBinding> {
        return when (viewType) {

            0 -> {
                ImageCarouselCardViewHolder(
                    ItemHomeImageCarouselCardBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent, false
                    ), listener
                )
            }

            1 -> {
                IconLinkGridCardViewHolder(
                    ItemHomeIconLinkGridCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            2 -> {
                FeedViewHolder(
                    ItemHomeFeedBinding.inflate(LayoutInflater.from(parent.context), parent, false),
                    listener
                )
            }

            3 -> {
                ImageTextScrollCardViewHolder(
                    ItemHomeImageTextScrollCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            4 -> {
                IconMiniScrollCardViewHolder(
                    ItemHomeIconMiniScrollCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            5 -> {
                RefreshCardViewHolder(
                    ItemHomeFeedRefreshCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    )
                )
            }

            6 -> {
                UserViewHolder(
                    ItemSearchUserBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                    ),
                    listener
                )
            }

            7 -> {
                TopicProductViewHolder(
                    ItemSearchTopicBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                    ),
                    listener
                )
            }

            8 -> {
                AppViewHolder(
                    ItemSearchApkBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                    ),
                    listener
                )
            }

            10 -> {
                FeedReplyViewHolder(
                    ItemFeedReplyBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                    ),
                    listener
                )
            }

            11 -> {
                CollectionViewHolder(
                    ItemCollectionListItemBinding.inflate(
                        LayoutInflater.from(parent.context), parent, false
                    ), listener
                )
            }

            12 -> {
                RecentHistoryViewHolder(
                    ItemRecentHistoryBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                    ), listener
                )
            }

            13 -> {
                ImageSquareScrollCardViewHolder(
                    ItemHomeImageSquareScrollCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            15 -> {
                ProductConfigListViewHolder(
                    ItemProductConfigListBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            16 -> {
                ProductListCardViewHolder(
                    ItemProductListCardBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            21 -> {
                NodeRatingViewHolder(
                    ItemUserNodeRatingBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            else -> throw IllegalArgumentException("viewType error: $viewType")
        }
    }

    override fun onBindViewHolder(
        holder: BaseViewHolder<ViewDataBinding>,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position)
        } else {
            if (payloads[0] == true) {
                when (holder) {
                    is FeedViewHolder -> {
                        holder.binding.setVariable(
                            BR.likeData,
                            Like(
                                currentList[position].likenum ?: "0",
                                currentList[position].userAction?.like ?: 0
                            )
                        )
                        holder.binding.executePendingBindings()
                    }

                    is FeedReplyViewHolder -> {
                        holder.binding.setVariable(
                            BR.likeData,
                            Like(
                                currentList[position].likenum ?: "0",
                                currentList[position].userAction?.like ?: 0
                            )
                        )
                        holder.binding.executePendingBindings()
                    }

                    is UserViewHolder -> {
                        holder.binding.isFollow = currentList[position].isFollow ?: 0
                        if (currentList[position].isFollow == 1) {
                            holder.binding.followBtn.text = "已关注"
                            holder.binding.followBtn.setTextColor(
                                holder.itemView.context.getColor(
                                    android.R.color.darker_gray
                                )
                            )
                        } else {
                            holder.binding.followBtn.text = "关注"
                            holder.binding.followBtn.setTextColor(
                                MaterialColors.getColor(
                                    holder.itemView.context,
                                    com.google.android.material.R.attr.colorPrimary,
                                    0
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        return when (currentList[position].entityType) {
            "card" -> {
                when (currentList[position].entityTemplate) {
                    "imageCarouselCard_1" -> 0
                    "iconLinkGridCard" -> 1
                    "imageTextScrollCard" -> 3

                    "iconMiniScrollCard" -> 4
                    "iconMiniGridCard" -> 4

                    "refreshCard" -> 5

                    "imageSquareScrollCard" -> 13

                    "productConfigList" -> 15

                    "listCard" ->
                        if (currentList[position].entities?.firstOrNull()?.entityType == "product")
                            16
                        else 7

                    else -> 7
                }
            }

            "feed" -> when (currentList[position].feedType) {
                "vote" -> 2
                else -> 2
            }

            "picture" -> 2

            "contacts" -> 6
            "user" -> 6

            "topic" -> 7
            "product" -> 7

            "apk" -> 8

            "feed_reply" -> 10

            "collection" -> 11

            "recentHistory" -> 12

            "nodeRating" -> 21

            else -> 7
        }
    }

}
