package com.knowra.core.ai.contract

import com.knowra.core.common.AppError

/** How a streamed answer fails, so that the reason isn't lost on the way to the screen. */
class AIException(val error: AppError, cause: Throwable? = null) : Exception(error.message, cause)
