package io.github.zenqingtao.nearfold.ui.screen.managedata

import io.github.zenqingtao.nearfold.data.db.CompleteLocation
import io.github.zenqingtao.nearfold.data.db.CompleteCollectionRoute

data class ManageDataUiState(
    val dataList: List<CompleteLocation> = emptyList(),
    val collectionRoutes: List<CompleteCollectionRoute> = emptyList(),
    val isLoading: Boolean = false
)
