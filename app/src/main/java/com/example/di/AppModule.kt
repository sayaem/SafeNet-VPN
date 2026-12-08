package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.core.Constants
import com.example.data.local.db.SafeNetDatabase
import com.example.data.local.db.ServerDao
import com.example.data.local.db.SessionHistoryDao
import com.example.data.local.db.SpeedTestDao
import com.example.data.remote.VpnGateApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SafeNetDatabase =
        Room.databaseBuilder(context, SafeNetDatabase::class.java, "safenet_vpn.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideServerDao(db: SafeNetDatabase): ServerDao = db.serverDao()

    @Provides
    fun provideSessionHistoryDao(db: SafeNetDatabase): SessionHistoryDao = db.sessionHistoryDao()

    @Provides
    fun provideSpeedTestDao(db: SafeNetDatabase): SpeedTestDao = db.speedTestDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
            .build()

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit =
        Retrofit.Builder()
            .baseUrl(Constants.VPN_GATE_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

    @Provides
    @Singleton
    fun provideVpnGateApi(retrofit: Retrofit): VpnGateApi =
        retrofit.create(VpnGateApi::class.java)
}
