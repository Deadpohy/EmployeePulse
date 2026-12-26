package ru.otklik.client

import androidx.lifecycle.ViewModel

class ClientViewModel : ViewModel() {
    val model = ClientModel(BuildConfig.API_BASE_URL)

    override fun onCleared() = model.close()
}
