package finance;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@SpringBootApplication
@RestController
@RequestMapping("/api")
public class FinanceFlow {
    public static void main(String[] args) {
        SpringApplication.run(FinanceFlow.class, args);
    }

    private final JdbcTemplate db;
    private final String upsertBudget;
    private final Pbkdf2PasswordEncoder passwords = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    public FinanceFlow(JdbcTemplate db, org.springframework.core.env.Environment env) {
        upsertBudget = env.matchesProfiles("cloud")
            ? "INSERT INTO budgets(owner,period,amount) VALUES(?,?,?) ON CONFLICT(owner,period) DO UPDATE SET amount=EXCLUDED.amount"
            : "MERGE INTO budgets(owner,period,amount) KEY(owner,period) VALUES(?,?,?)";
        this.db = db;
    }

    record Credentials(@NotNull @Pattern(regexp="[a-zA-Z0-9_]{3,32}") String username,
                       @NotBlank @Size(min=8,max=100) String password) {}
    record User(long id, String username) {}
    record Entry(@NotBlank @Size(max=80) String title,
                 @NotNull @Pattern(regexp="Food|Home|Transport|Shopping|Health|Leisure|Salary|Other") String category,
                 @NotNull @Positive @Digits(integer=10,fraction=2) BigDecimal amount,
                 @NotNull Boolean income, @NotNull LocalDate booked) {}
    record Limit(@NotNull @PositiveOrZero @Digits(integer=10,fraction=2) BigDecimal amount) {}

    @GetMapping("/me")
    User current(HttpSession session) {
        if (session.getAttribute("user") instanceof User user) return user;
        throw new ResponseStatusException(UNAUTHORIZED);
    }

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    User register(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        try {
            db.update("INSERT INTO accounts(username,password_hash) VALUES(?,?)",
                      input.username(), passwords.encode(input.password()));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT);
        }
        return login(input, request);
    }

    @PostMapping("/login")
    User login(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        var users = db.query("SELECT * FROM accounts WHERE username=?", (rs, i) -> {
            if (!passwords.matches(input.password(), rs.getString("password_hash")))
                throw new ResponseStatusException(UNAUTHORIZED);
            return new User(rs.getLong("id"), input.username());
        }, input.username());
        if (users.isEmpty()) throw new ResponseStatusException(UNAUTHORIZED);
        var session = request.getSession();
        request.changeSessionId();
        session.setAttribute("user", users.get(0));
        return users.get(0);
    }

    @DeleteMapping("/session")
    void logout(HttpSession session) {
        session.invalidate();
    }

    @GetMapping("/transactions")
    Object list(@RequestParam YearMonth month, HttpSession session) {
        long owner = current(session).id();
        var rows = db.queryForList("""
            SELECT id AS "id", title AS "title", category AS "category", amount AS "amount",
                   income AS "income", booked AS "booked"
            FROM entries WHERE owner=? AND booked BETWEEN ? AND ?
            ORDER BY booked DESC, id DESC
            """, owner, month.atDay(1), month.atEndOfMonth());
        var budget = db.queryForObject("SELECT COALESCE(MAX(amount),0) FROM budgets WHERE owner=? AND period=?",
                                       BigDecimal.class, owner, month.toString());
        return Map.of("entries",rows,"budget",budget);
    }

    @PostMapping("/transactions")
    @ResponseStatus(CREATED)
    void create(@Valid @RequestBody Entry e, HttpSession session) {
        db.update("INSERT INTO entries(owner,title,category,amount,income,booked) VALUES(?,?,?,?,?,?)",
                  current(session).id(),e.title().strip(),e.category(),e.amount(),e.income(),e.booked());
    }

    @PutMapping("/transactions/{id}")
    void edit(@PathVariable long id, @Valid @RequestBody Entry e, HttpSession session) {
        int count = db.update("""
            UPDATE entries SET title=?,category=?,amount=?,income=?,booked=? WHERE owner=? AND id=?
            """, e.title().strip(),e.category(),e.amount(),e.income(),e.booked(),current(session).id(),id);
        if (count == 0) throw new ResponseStatusException(NOT_FOUND);
    }

    @DeleteMapping("/transactions/{id}")
    void delete(@PathVariable long id, HttpSession session) {
        if (db.update("DELETE FROM entries WHERE owner=? AND id=?", current(session).id(),id) == 0)
            throw new ResponseStatusException(NOT_FOUND);
    }

    @PutMapping("/budget")
    void budget(@RequestParam YearMonth month, @Valid @RequestBody Limit limit, HttpSession session) {
        db.update(upsertBudget,
                  current(session).id(),month.toString(),limit.amount());
    }
}
