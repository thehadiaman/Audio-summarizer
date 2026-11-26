package com.hadiaman.callsum.di

import com.hadiaman.callsum.work.SummaryQueue
import com.hadiaman.callsum.work.WorkManagerSummaryQueue
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class WorkModule {
    @Binds
    abstract fun bindSummaryQueue(impl: WorkManagerSummaryQueue): SummaryQueue
}
