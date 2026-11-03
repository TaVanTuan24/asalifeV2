package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow

class ObserveWalletUseCase(
    private val walletRepository: WalletRepository,
) {
    operator fun invoke(userId: String): Flow<Long> = walletRepository.observeBalance(userId)
}
