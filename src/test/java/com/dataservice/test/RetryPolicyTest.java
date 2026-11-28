package com.dataservice.test;

import com.dataservice.DataServiceSpringController;
import com.dataservice.repository.DataRepository;
import com.dataservice.service.DataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = DataServiceSpringController.class)
public class RetryPolicyTest {

    @Autowired
    DataService service;

    @MockitoBean
    DataRepository repository;

    @Test
    public void transientFailuresAreRetried() {
        when(repository.findById(1L)).thenThrow(new TransientDataAccessResourceException("connection reset"));
        assertThrows(TransientDataAccessResourceException.class, () -> service.getData(1L));
        verify(repository, times(3)).findById(1L);
    }

    @Test
    public void permanentFailuresAreNotRetried() {
        when(repository.findById(2L)).thenThrow(new DataIntegrityViolationException("constraint"));
        assertThrows(DataIntegrityViolationException.class, () -> service.getData(2L));
        verify(repository, times(1)).findById(2L);
    }
}
