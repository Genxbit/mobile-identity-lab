package dev.mobileidentitylab.domain.session

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Changes when lab data is reset or the app switches backends. */
@Singleton
internal class LabGeneration @Inject constructor() {
    private val current = MutableStateFlow(0L)
    val state = current.asStateFlow()

    fun advance() = current.update { it + 1 }
}
