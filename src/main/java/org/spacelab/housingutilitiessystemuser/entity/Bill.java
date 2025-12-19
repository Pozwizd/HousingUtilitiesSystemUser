package org.spacelab.housingutilitiessystemuser.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Data
@Document
public class Bill {
    @Id
    private String id;
    private String billNumber; // Номер квитанции
    private LocalDate date; // Дата счета
}
