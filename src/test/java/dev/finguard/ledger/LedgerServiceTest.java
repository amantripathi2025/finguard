package dev.finguard.ledger;

import dev.finguard.account.Account;
import dev.finguard.account.AccountRepository;
import dev.finguard.user.User;
import dev.finguard.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class LedgerServiceTest {

    @Autowired LedgerService ledger;
    @Autowired UserRepository users;
    @Autowired AccountRepository accounts;
    @Autowired PostingRepository postings;

    @Test
    void transferMovesMoneyAndKeepsTheLedgerBalanced() {
        // naya user + do wallets
        User user = users.save(new User("t-" + UUID.randomUUID() + "@test.com", "hash"));
        Account from = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));
        Account to = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));

        // from me 1000 daalo
        ledger.deposit(from.getId(), user.getId(), new BigDecimal("1000"));

        // 100 transfer karo
        ledger.transfer(new TransferRequest(from.getId(), to.getId(), new BigDecimal("100")),
                user.getId(), "test-key-" + UUID.randomUUID());

        // from = 900, to = 100
        assertThat(postings.balanceOf(from.getId())).isEqualByComparingTo("900");
        assertThat(postings.balanceOf(to.getId())).isEqualByComparingTo("100");
    }

    @Test
    void sameIdempotencyKeyMovesMoneyOnlyOnce() {
        User user = users.save(new User("t-" + UUID.randomUUID() + "@test.com", "hash"));
        Account from = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));
        Account to = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));

        ledger.deposit(from.getId(), user.getId(), new BigDecimal("1000"));

        String key = "idem-" + UUID.randomUUID();
        TransferRequest req = new TransferRequest(from.getId(), to.getId(), new BigDecimal("100"));

        // wahi request do baar, wahi key
        UUID first = ledger.transfer(req, user.getId(), key);
        UUID second = ledger.transfer(req, user.getId(), key);

        // wahi journal entry wapas aayi, aur paisa ek hi baar kata
        assertThat(second).isEqualTo(first);
        assertThat(postings.balanceOf(from.getId())).isEqualByComparingTo("900");
        assertThat(postings.balanceOf(to.getId())).isEqualByComparingTo("100");
    }

    @Test
    void sameKeyWithDifferentRequestIsRejected() {
        User user = users.save(new User("t-" + UUID.randomUUID() + "@test.com", "hash"));
        Account from = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));
        Account to = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));

        ledger.deposit(from.getId(), user.getId(), new BigDecimal("1000"));

        String key = "idem-" + UUID.randomUUID();
        ledger.transfer(new TransferRequest(from.getId(), to.getId(), new BigDecimal("100")),
                user.getId(), key);

        // wahi key, par amount 70 -> reject hona chahiye
        assertThatThrownBy(() -> ledger.transfer(
                new TransferRequest(from.getId(), to.getId(), new BigDecimal("70")),
                user.getId(), key))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parallelTransfersNeverOverspend() throws Exception {
        User user = users.save(new User("t-" + UUID.randomUUID() + "@test.com", "hash"));
        Account from = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));
        Account to = accounts.save(new Account(user.getId(), "USER_WALLET", "INR"));

        ledger.deposit(from.getId(), user.getId(), new BigDecimal("500"));

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            String key = "c-" + i + "-" + UUID.randomUUID();
            futures.add(pool.submit(() -> {
                start.await();   // sab ek saath chalu honge
                try {
                    ledger.transfer(new TransferRequest(from.getId(), to.getId(), new BigDecimal("100")),
                            user.getId(), key);
                } catch (IllegalArgumentException e) {
                    // insufficient funds — kuch threads ke liye expected hai
                }
                return null;
            }));
        }

        start.countDown();
        for (Future<?> f : futures) f.get();
        pool.shutdown();

        // 500 me se 100 × 5 hi ja sakte hain — 10 me se 5 fail hone chahiye
        assertThat(postings.balanceOf(from.getId())).isEqualByComparingTo("0");
        assertThat(postings.balanceOf(to.getId())).isEqualByComparingTo("500");
    }
}
