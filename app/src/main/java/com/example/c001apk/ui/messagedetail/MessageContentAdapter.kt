package com.example.c001apk.ui.messagedetail

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.BR
import com.example.c001apk.adapter.ItemListener
import com.example.c001apk.databinding.ItemMessageContentBinding
import com.example.c001apk.databinding.ItemMessageListBinding
import com.example.c001apk.databinding.ItemMessageUserBinding
import com.example.c001apk.logic.model.Like
import com.example.c001apk.logic.model.MessageResponse
import com.example.c001apk.ui.chat.ChatActivity
import com.example.c001apk.ui.feed.FeedActivity
import com.example.c001apk.util.DateUtils
import com.example.c001apk.util.ImageUtil
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.NetWorkUtil.openLink
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.Utils.richToString

class MessageContentAdapter(
    private val type: String,
    private val listener: ItemListener
) : ListAdapter<MessageResponse.Data, RecyclerView.ViewHolder>(MessageDiffCallback()) {

    class UserViewHolder(
        val binding: ItemMessageUserBinding,
        val type: String,
        val listener: ItemListener
    ) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(data: MessageResponse.Data) {
            binding.setVariable(BR.type, type)
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
            binding.executePendingBindings()
        }

    }

    class ListViewHolder(
        val binding: ItemMessageListBinding,
        val listener: ItemListener
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.setVariable(BR.listener, listener)
            itemView.setOnClickListener {
                val data = binding.data ?: return@setOnClickListener
                val myUid = PrefManager.uid.toLongOrNull()
                val otherUid = data.messageUid?.toLongOrNull()
                val ukey = data.ukey ?: if (myUid != null && otherUid != null)
                    "${minOf(myUid, otherUid)}_${maxOf(myUid, otherUid)}"
                else "${PrefManager.uid}_${data.messageUid}"
                IntentUtil.startActivity<ChatActivity>(itemView.context) {
                    putExtra("ukey", ukey)
                    putExtra("uid", data.messageUid)
                    putExtra("username", data.messageUsername)
                }
            }
        }

        fun bind(data: MessageResponse.Data) {
            binding.data = data
            binding.uname.text = data.messageUsername
            binding.date.text = DateUtils.fromToday(data.dateline)
            binding.preview.text = data.message.richToString()
            binding.badge.isVisible = (data.unreadNum ?: 0) > 0
            binding.badge.text = data.unreadNum?.toString().orEmpty()
            binding.executePendingBindings()
        }
    }

    class MessageViewHolder(
        val binding: ItemMessageContentBinding,
        val type: String,
        val listener: ItemListener
    ) :
        RecyclerView.ViewHolder(binding.root) {
        var id: String = ""
        var url: String? = null

        init {
            itemView.setOnClickListener {
                if (type == "feedLike") {
                    url?.let { openLink(itemView.context, it, null) }
                } else {
                    IntentUtil.startActivity<FeedActivity>(itemView.context) {
                        putExtra("id", id)
                    }
                }
            }
        }

        fun bind(data: MessageResponse.Data) {
            id = data.id
            url = data.url
            binding.setVariable(BR.type, type)
            binding.setVariable(BR.data, data)
            binding.setVariable(BR.listener, listener)
            binding.setVariable(BR.likeData, Like(data.likenum, data.userAction?.like ?: 0))

            binding.executePendingBindings()
            if (type == "feedLike") {
                val avatar = listOf(
                    data.likeAvatar, data.likeUserInfo?.userAvatar,
                    data.fromUserAvatar, data.messageUserAvatar
                ).firstOrNull { !it.isNullOrEmpty() }
                if (!avatar.isNullOrEmpty()) {
                    binding.avatar.isVisible = true
                    ImageUtil.showIMG(binding.avatar, avatar)
                }
                val name = listOf(
                    data.likeUsername, data.likeUserInfo?.username,
                    data.fromusername
                ).firstOrNull { !it.isNullOrEmpty() }
                if (!name.isNullOrEmpty()) binding.uname.text = name
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            0 -> {
                MessageViewHolder(
                    ItemMessageContentBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), type, listener
                )
            }

            1 -> {
                UserViewHolder(
                    ItemMessageUserBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), type, listener
                )
            }

            2 -> {
                ListViewHolder(
                    ItemMessageListBinding.inflate(
                        LayoutInflater.from(parent.context), parent,
                        false
                    ), listener
                )
            }

            else -> throw IllegalArgumentException("invalid type")
        }

    }

    override fun getItemViewType(position: Int): Int {
        return when (type) {
            "atMe" -> 0
            "atCommentMe" -> 0
            "feedLike" -> 0
            "contactsFollow" -> 1
            "list" -> 2
            else -> throw IllegalArgumentException("invalid type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {

            is UserViewHolder -> {
                holder.bind(currentList[position])
            }

            is ListViewHolder -> {
                holder.bind(currentList[position])
            }

            is MessageViewHolder -> {
                holder.bind(currentList[position])
            }
        }
    }

}

class MessageDiffCallback : DiffUtil.ItemCallback<MessageResponse.Data>() {
    override fun areItemsTheSame(
        oldItem: MessageResponse.Data,
        newItem: MessageResponse.Data
    ): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(
        oldItem: MessageResponse.Data,
        newItem: MessageResponse.Data
    ): Boolean {
        return oldItem.id == newItem.id
    }
}
