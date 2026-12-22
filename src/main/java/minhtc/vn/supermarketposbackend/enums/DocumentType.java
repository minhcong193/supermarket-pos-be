package minhtc.vn.supermarketposbackend.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * R-GD-06: Tiền tố + 6 chữ số tăng dần theo chi nhánh.
 */
@Getter
@RequiredArgsConstructor
public enum DocumentType {
    ORDER("HD"),
    RETURN("TH"),
    PURCHASE("PN"),
    STOCKTAKE("KK"),
    DISPOSAL("XH");

    private final String prefix;
}