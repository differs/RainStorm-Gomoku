package com.gomoku.client.di

import android.content.Context
import com.gomoku.client.ai.GomokuAI
import com.gomoku.client.crypto.ConnectionManager
import com.gomoku.client.crypto.CryptoService
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.crypto.SecureKeyStorage
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameHistoryRepository
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.data.websocket.GomokuWebSocketClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        // 添加日志拦截器，用于观察 WebSocket PING/PONG 帧
        // 注意：OkHttp 日志级别 BODY 会显示所有帧，包括 PING/PONG
        val loggingInterceptor = HttpLoggingInterceptor { message ->
            // 过滤 WebSocket 相关的日志
            if (message.contains("Ping") || message.contains("Pong") || message.contains("WebSocket")) {
                android.util.Log.d("OkHttpWebSocket", message)
            }
        }.apply {
            level = HttpLoggingInterceptor.Level.HEADERS
        }

        return OkHttpClient.Builder()
            .pingInterval(15, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideWebSocketClient(okHttpClient: OkHttpClient): GomokuWebSocketClient {
        return GomokuWebSocketClient(okHttpClient)
    }

    @Provides
    @Singleton
    fun provideGameHistoryRepository(@ApplicationContext context: Context): GameHistoryRepository {
        return GameHistoryRepository(context)
    }

    @Provides
    @Singleton
    fun provideGameStateRepository(
        @ApplicationContext context: Context,
        historyRepository: GameHistoryRepository
    ): GameStateRepository {
        return GameStateRepository(context, historyRepository)
    }

    @Provides
    @Singleton
    fun provideGameNetworkRepository(
        webSocketClient: GomokuWebSocketClient,
        cryptoService: CryptoService,
        stateRepository: GameStateRepository
    ): GameNetworkRepository {
        return GameNetworkRepository(webSocketClient, cryptoService, stateRepository)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object CryptoModule {

    @Provides
    @Singleton
    fun provideSecureKeyStorage(@ApplicationContext context: Context): SecureKeyStorage {
        return SecureKeyStorage(context)
    }

    @Provides
    @Singleton
    fun provideKeyUnlockManager(@ApplicationContext context: Context): KeyUnlockManager {
        return KeyUnlockManager(context)
    }

    @Provides
    @Singleton
    fun provideCryptoService(
        @ApplicationContext context: Context,
        secureKeyStorage: SecureKeyStorage,
        keyUnlockManager: KeyUnlockManager
    ): CryptoService {
        return CryptoService(context, secureKeyStorage, keyUnlockManager)
    }

    @Provides
    @Singleton
    fun provideConnectionManager(
        networkRepository: GameNetworkRepository,
        cryptoService: CryptoService
    ): ConnectionManager {
        return ConnectionManager(networkRepository, cryptoService)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AIModule {

    @Provides
    @Singleton
    fun provideGomokuAI(): GomokuAI {
        return GomokuAI()
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PreferencesModule {

    @Provides
    @Singleton
    fun providePreferencesManager(@ApplicationContext context: Context): PreferencesManager {
        return PreferencesManager(context)
    }
}
