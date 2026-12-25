package finance;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:tests")
@AutoConfigureMockMvc
class FinanceFlowTest {
    @Autowired MockMvc api;
    String entry = """
        {"title":"Lunch","amount":18.75,"category":"Food","income":false,"booked":"2026-12-31"}
        """;
    String list = "/api/transactions?month=2026-12";

    MockHttpSession register(String name) throws Exception {
        return (MockHttpSession) api.perform(post("/api/register").contentType("application/json")
            .content("{\"username\":\"" + name + "\",\"password\":\"example123\"}"))
            .andExpect(status().isCreated()).andReturn().getRequest().getSession();
    }

    @Test void accessAndValidation() throws Exception {
        api.perform(get(list)).andExpect(status().isUnauthorized());
        var user = register("alice");
        api.perform(post("/api/transactions").session(user).contentType("application/json")
            .content(entry.replace("18.75","-2"))).andExpect(status().isBadRequest());
    }

    @Test void monthlyLedgerAndOwnership() throws Exception {
        var user = register("bob");
        var other = register("sam");
        api.perform(post("/api/transactions").session(user).contentType("application/json").content(entry))
            .andExpect(status().isCreated());
        api.perform(put("/api/budget?month=2026-12").session(user).contentType("application/json")
            .content("{\"amount\":50}")).andExpect(status().isOk());
        api.perform(put("/api/budget?month=2026-12").session(user).contentType("application/json")
            .content("{\"amount\":100}")).andExpect(status().isOk());
        api.perform(get(list).session(user)).andExpect(jsonPath("$.budget").value(100))
            .andExpect(jsonPath("$.entries[0].booked").value("2026-12-31"));
        api.perform(get(list).session(other)).andExpect(jsonPath("$.entries").isEmpty())
            .andExpect(jsonPath("$.budget").value(0));
        api.perform(get(list.replace("12","11")).session(user)).andExpect(jsonPath("$.entries").isEmpty());
        String url = "/api/transactions/1";
        api.perform(delete(url).session(other)).andExpect(status().isNotFound());
        api.perform(put(url).session(other).contentType("application/json").content(entry))
            .andExpect(status().isNotFound());
        api.perform(put(url).session(user).contentType("application/json").content(entry.replace("Lunch","Dinner")))
            .andExpect(status().isOk());
        api.perform(get(list).session(user)).andExpect(jsonPath("$.entries[0].title").value("Dinner"));
        api.perform(delete(url).session(user)).andExpect(status().isOk());
        api.perform(get(list).session(user)).andExpect(jsonPath("$.entries").isEmpty());
    }
}
