package vn.ute.utecommerce.service;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthorWalletService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final WalletAccountCryptoService crypto;

    public AuthorWalletService(JdbcTemplate jdbc, PasswordEncoder passwords, WalletAccountCryptoService crypto) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.crypto = crypto;
    }

    public boolean passwordMatches(String email, String rawPassword) {
        List<String> hashes = jdbc.query("select password_hash from users where email = ? and status = 'ACTIVE'",
            (rs, row) -> rs.getString(1), email);
        return !hashes.isEmpty() && rawPassword != null && passwords.matches(rawPassword, hashes.getFirst());
    }

    public long adminId(String email) {
        return jdbc.queryForObject("select id from users where email = ? and status = 'ACTIVE'", Long.class, email);
    }

    public Map<String, Object> wallet(String email) {
        Long authorId = userId(email);
        long balance = balance(authorId);
        long earned = jdbc.queryForObject("select coalesce(sum(amount_vnd),0) from wallet_ledger where author_id = ? and entry_type = 'SALE_EARNING'", Long.class, authorId);
        long pending = jdbc.queryForObject("select coalesce(sum(amount_vnd),0) from withdrawal_requests where author_id = ? and status = 'PENDING'", Long.class, authorId);
        return Map.of("balance", balance, "earned", earned, "pending", pending);
    }

    public List<Map<String, Object>> history(String email) {
        return jdbc.queryForList("""
            select entry_type, amount_vnd, description,
                   to_char(created_at at time zone 'Asia/Ho_Chi_Minh', 'DD/MM/YYYY HH24:MI') as created_display
            from wallet_ledger where author_id = (select id from users where email = ?)
            order by created_at desc, id desc limit 100
            """, email);
    }

    public List<Map<String, Object>> withdrawals(String email) {
        return jdbc.queryForList("""
            select id, amount_vnd, bank_name, account_holder, status, admin_note,
                   to_char(created_at at time zone 'Asia/Ho_Chi_Minh', 'DD/MM/YYYY HH24:MI') as created_display
            from withdrawal_requests where author_id = (select id from users where email = ?)
            order by created_at desc limit 50
            """, email);
    }

    @Transactional
    public long requestWithdrawal(String email, long amount, String bankName, String accountHolder, String accountNumber) {
        if (amount <= 0) throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0.");
        String bank = clean(bankName, 120, "Tên ngân hàng");
        String holder = clean(accountHolder, 150, "Tên chủ tài khoản");
        String account = accountNumber == null ? "" : accountNumber.replaceAll("\\s+", "");
        if (!account.matches("[A-Za-z0-9-]{6,34}")) throw new IllegalArgumentException("Số tài khoản ngân hàng không hợp lệ.");
        Long authorId = userId(email);
        jdbc.queryForObject("select id from users where id = ? for update", Long.class, authorId);
        long available = balance(authorId);
        if (amount > available) throw new IllegalArgumentException("Số dư khả dụng không đủ cho yêu cầu rút này.");
        String encrypted = crypto.encrypt(account);
        Long requestId = jdbc.queryForObject("""
            insert into withdrawal_requests(author_id, amount_vnd, bank_name, account_holder, account_number_encrypted)
            values (?, ?, ?, ?, ?) returning id
            """, Long.class, authorId, amount, bank, holder, encrypted);
        jdbc.update("""
            insert into wallet_ledger(author_id, entry_type, amount_vnd, withdrawal_id, description)
            values (?, 'WITHDRAWAL_RESERVED', ?, ?, ?)
            """, authorId, -amount, requestId, "Giữ số dư cho lệnh rút #" + requestId);
        return requestId;
    }

    public List<Map<String, Object>> pendingWithdrawals() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
            select w.id, w.author_id, u.full_name as author_name, u.email as author_email,
                   w.amount_vnd, w.bank_name, w.account_holder, w.account_number_encrypted,
                   to_char(w.created_at at time zone 'Asia/Ho_Chi_Minh', 'DD/MM/YYYY HH24:MI') as created_display
            from withdrawal_requests w join users u on u.id = w.author_id
            where w.status = 'PENDING' order by w.created_at, w.id
            """);
        rows.forEach(row -> {
            row.put("account_number", crypto.decrypt((String) row.remove("account_number_encrypted")));
        });
        return rows;
    }

    @Transactional
    public void settle(long requestId, long adminId, boolean paid, String note) {
        List<Map<String, Object>> rows = jdbc.queryForList("select id, author_id, amount_vnd, status from withdrawal_requests where id = ? for update", requestId);
        if (rows.isEmpty()) throw new IllegalArgumentException("Không tìm thấy lệnh rút.");
        Map<String, Object> row = rows.getFirst();
        if (!"PENDING".equals(row.get("status"))) throw new IllegalArgumentException("Lệnh rút này đã được xử lý.");
        long authorId = ((Number) row.get("author_id")).longValue();
        long amount = ((Number) row.get("amount_vnd")).longValue();
        String safeNote = note == null ? "" : note.trim();
        if (safeNote.length() > 500) safeNote = safeNote.substring(0, 500);
        if (paid) {
            jdbc.update("update withdrawal_requests set status='PAID', admin_id=?, admin_note=?, settled_at=now() where id=? and status='PENDING'", adminId, safeNote, requestId);
        } else {
            jdbc.update("update withdrawal_requests set status='REJECTED', admin_id=?, admin_note=?, settled_at=now() where id=? and status='PENDING'", adminId, safeNote, requestId);
            jdbc.update("insert into wallet_ledger(author_id, entry_type, amount_vnd, withdrawal_id, description) values (?, 'WITHDRAWAL_RELEASED', ?, ?, ?)",
                authorId, amount, requestId, "Hoàn số dư từ lệnh rút bị từ chối #" + requestId);
        }
    }

    private long balance(long authorId) {
        return jdbc.queryForObject("select coalesce(sum(amount_vnd),0) from wallet_ledger where author_id = ?", Long.class, authorId);
    }

    private Long userId(String email) {
        return jdbc.queryForObject("select id from users where email = ? and status = 'ACTIVE'", Long.class, email);
    }

    private String clean(String value, int max, String label) {
        String result = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (result.isBlank() || result.length() > max) throw new IllegalArgumentException(label + " không hợp lệ.");
        return result;
    }
}
