package com.github.korurg.di

import com.github.korurg.feature.docker.DockerNetworkService
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.shared.serialization.AppJson
import org.koin.dsl.module

/** Docker CLI transport shared by the container-managing integrations. */
fun dockerModule() = module {
    single { DockerService(AppJson.network) }
    single { DockerNetworkService(AppJson.network) }
}
