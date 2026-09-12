package lv.aki.verina.web.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface WebControlStatus {
    data object Stopped : WebControlStatus
    data object Starting : WebControlStatus
    data class Running(val port: Int) : WebControlStatus
    data class Error(val message: String) : WebControlStatus
}

object WebControlStatusStore {
    private val mutableStatus = MutableStateFlow<WebControlStatus>(WebControlStatus.Stopped)
    val status: StateFlow<WebControlStatus> = mutableStatus.asStateFlow()

    fun update(status: WebControlStatus) {
        mutableStatus.value = status
    }
}
