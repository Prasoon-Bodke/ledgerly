package com.prasoon.ledgerly.domain.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

fun <T> suspendCall(block: suspend () -> T): Flow<T> = flow {
    emit(block())
}