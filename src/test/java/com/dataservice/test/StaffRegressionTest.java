package com.dataservice.test;

import com.dataservice.DataServiceSpringController;
import com.dataservice.dto.DataDTO;
import com.dataservice.service.DataService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = DataServiceSpringController.class)
@TestPropertySource(properties = {"management.endpoints.web.exposure.include=", "spring.test.mockmvc.print=true"})
public class StaffRegressionTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private DataService dataService;

    private MockMvc mvc;
    private ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    public void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @WithMockUser
    @DisplayName("Verify update succeeds when ID > 128 (outside JVM Long cache pool)")
    public void shouldUpdateDataWithHighValueId() throws Exception {
        // High ID outside JVM cache range (-128 to 127)
        Long highId = 5000L;
        DataDTO dto = new DataDTO(highId, "Staff Dish", "High value ID test");

        when(dataService.getData(highId)).thenReturn(dto);

        mvc.perform(put("/api/v1/data/" + highId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(dto)))
                .andExpect(status().isNoContent());

        verify(dataService).updateData(org.mockito.ArgumentMatchers.any(DataDTO.class));
    }

    @Test
    @WithMockUser
    @DisplayName("Verify update rejects when path ID does not match body ID")
    public void shouldRejectWhenPathIdDiffersFromBodyId() throws Exception {
        Long pathId = 5000L;
        Long bodyId = 5001L;
        DataDTO dto = new DataDTO(bodyId, "Mismatched Dish", "Mismatch test");

        when(dataService.getData(pathId)).thenReturn(new DataDTO(pathId, "Existing", "Existing"));

        mvc.perform(put("/api/v1/data/" + pathId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(dto)))
                .andExpect(status().isNotFound());
    }
}
