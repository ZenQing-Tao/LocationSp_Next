package io.github.zenqingtao.groundfold.ui.screen.managedata

import io.github.zenqingtao.groundfold.data.db.CompleteLocation
import io.github.zenqingtao.groundfold.data.db.CompleteCollectionRoute

data class ManageDataUiState(
    val dataList: List<CompleteLocation> = emptyList(),
    val collectionRoutes: List<CompleteCollectionRoute> = emptyList(),
    val isLoading: Boolean = false
)
