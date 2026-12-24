package com.example.c001apk.ui.history

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.c001apk.logic.model.FeedEntity
import com.example.c001apk.logic.repository.BlackListRepo
import com.example.c001apk.logic.repository.HistoryFavoriteRepo
import com.example.c001apk.logic.repository.NetworkRepo
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = HistoryViewModel.Factory::class)
class HistoryViewModel @AssistedInject constructor(
    @Assisted val type: String,
    private val blackListRepo: BlackListRepo,
    private val historyRepo: HistoryFavoriteRepo,
    private val networkRepo: NetworkRepo,
) : ViewModel() {

    init {
        backfillMissing()
    }

    private fun backfillMissing() {
        viewModelScope.launch(Dispatchers.IO) {
            val missing = historyRepo.loadAll(type).filter {
                it.uname.isEmpty() || it.message.isEmpty() ||
                    (it.pubDate.toLongOrNull() ?: 0L) <= 0L
            }
            missing.forEach { entity ->
                val data = networkRepo.getFeedContent(entity.fid, null)
                    .first().getOrNull()?.data
                if (data != null) {
                    historyRepo.update(
                        type,
                        entity.copy(
                            uid = data.uid.orEmpty().ifEmpty { entity.uid },
                            uname = data.username.orEmpty(),
                            avatar = data.userAvatar.orEmpty(),
                            device = data.deviceTitle.orEmpty(),
                            message = data.message.orEmpty()
                                .ifEmpty { data.messageTitle.orEmpty() },
                            pubDate = (data.dateline ?: 0L).toString()
                        ).apply { id = entity.id }
                    )
                }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(type: String): HistoryViewModel
    }

    val browseLiveData: LiveData<List<FeedEntity>> =
        if (type == "browse") {
            historyRepo.loadAllHistoryListLive()
        } else {
            historyRepo.loadAllFavoriteListLive()
        }

    fun saveUid(uid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            blackListRepo.saveUid(uid)
        }
    }

    fun deleteAll() {
        viewModelScope.launch(Dispatchers.IO) {
            when (type) {
                "browse" -> historyRepo.deleteAllHistory()
                "favorite" -> historyRepo.deleteAllFavorite()
                else -> {}
            }
        }
    }

    fun delete(fid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            when (type) {
                "browse" -> historyRepo.deleteHistory(fid)
                "favorite" -> historyRepo.deleteFavorite(fid)
                else -> {}
            }
        }
    }

    fun saveHistory(
        id: String,
        uid: String,
        username: String,
        userAvatar: String,
        deviceTitle: String,
        message: String,
        dateline: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            historyRepo.saveHistory(
                id,
                uid,
                username,
                userAvatar,
                deviceTitle,
                message,
                dateline,
            )
        }
    }

}
