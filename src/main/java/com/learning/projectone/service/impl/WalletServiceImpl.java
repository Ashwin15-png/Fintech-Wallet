package com.learning.projectone.service.impl;

import com.learning.projectone.dto.response.WalletLookupResponse;
import com.learning.projectone.dto.response.WalletResponse;
import com.learning.projectone.entity.User;
import com.learning.projectone.entity.Wallet;
import com.learning.projectone.enums.WalletStatus;
import com.learning.projectone.enums.WalletType;
import com.learning.projectone.exception.ResourceNotFoundException;
import com.learning.projectone.exception.UnauthorizedActionException;
import com.learning.projectone.repository.UserRepository;
import com.learning.projectone.repository.WalletRepository;
import com.learning.projectone.service.WalletService;
import com.learning.projectone.util.CurrencyUtil;
import com.learning.projectone.util.ReferenceGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final UserRepository userRepository;

    public WalletServiceImpl(WalletRepository walletRepository, UserRepository userRepository) {
        this.walletRepository = walletRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public List<Wallet> createDefaultWalletsForUser(User user) {
        List<Wallet> wallets = new ArrayList<>();
        wallets.add(createWalletIfAbsent(user, WalletType.MAIN, "FWM"));
        wallets.add(createWalletIfAbsent(user, WalletType.SAVINGS, "FWS"));
        return wallets;
    }

    private Wallet createWalletIfAbsent(User user, WalletType type, String prefix) {
        return walletRepository.findByUserIdAndWalletType(user.getId(), type)
                .orElseGet(() -> {
                    Wallet wallet = new Wallet();
                    wallet.setUser(user);
                    wallet.setWalletType(type);
                    wallet.setWalletNumber(ReferenceGenerator.walletNumber(prefix));
                    wallet.setCurrency(CurrencyUtil.DEFAULT_CURRENCY);
                    wallet.setBalance(CurrencyUtil.ZERO);
                    wallet.setStatus(WalletStatus.ACTIVE);
                    return walletRepository.save(wallet);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public List<WalletResponse> getUserWallets(Long userId) {
        return walletRepository.findByUserIdOrderByWalletTypeAsc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getWalletById(Long userId, Long walletId, boolean isAdmin) {
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found: " + walletId));
        if (!isAdmin && !wallet.getUser().getId().equals(userId)) {
            throw new UnauthorizedActionException("You cannot access another user's wallet");
        }
        return toResponse(wallet);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletLookupResponse lookupRecipientByEmail(String email) {
        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No FinWallet user found with email: " + email));
        Wallet mainWallet = getWalletForUser(user.getId(), WalletType.MAIN);
        return new WalletLookupResponse(user.getId(), user.getFullName(), user.getEmail(), mainWallet.getWalletNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public Wallet getWalletForUser(Long userId, WalletType walletType) {
        return walletRepository.findByUserIdAndWalletType(userId, walletType)
                .orElseThrow(() -> new ResourceNotFoundException(
                        walletType + " wallet not found for user " + userId));
    }

    @Override
    public WalletResponse toResponse(Wallet wallet) {
        User owner = wallet.getUser();
        return new WalletResponse(
                wallet.getId(),
                wallet.getWalletNumber(),
                owner.getId(),
                owner.getFullName(),
                owner.getEmail(),
                wallet.getWalletType(),
                wallet.getCurrency(),
                CurrencyUtil.scale(wallet.getBalance()),
                wallet.getStatus(),
                wallet.getCreatedAt()
        );
    }
}

