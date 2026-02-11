package com.gomoku.client.di

import com.gomoku.client.crypto.KeyUnlockManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent

@EntryPoint
@InstallIn(ActivityComponent::class)
interface ViewModelEntryPoint {
    fun keyUnlockManager(): KeyUnlockManager
}
