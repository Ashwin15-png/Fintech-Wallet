package com.learning.projectone.service;

import com.learning.projectone.dto.response.WalletLookupResponse;
import com.learning.projectone.dto.response.WalletResponse;
import com.learning.projectone.entity.User;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.enums.WalletType;

import java.util.List;

public interface WalletService {

    List<Wallet> createDefaultWalletsForUser(User user);

    List<WalletResponse> getUserWallets(Long userId);

    WalletResponse getWalletById(Long userId, Long walletId, boolean isAdmin);

    WalletLookupResponse lookupRecipientByEmail(String email);

    Wallet getWalletForUser(Long userId, WalletType walletType);

    WalletResponse toResponse(Wallet wallet);
}

