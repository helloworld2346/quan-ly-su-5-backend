package org.example.quanlysu5.Dto.Response.DonVi;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class QuanSoBienCheResponse {
    String maDonVi;
    String tenDonvi;
    int quanSoTong;
    int quanSoHsqBs;
    int quanSoSiQuan;
    int quanSoQncn;
}