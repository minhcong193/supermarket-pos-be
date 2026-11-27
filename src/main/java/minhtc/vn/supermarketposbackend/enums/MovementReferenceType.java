package minhtc.vn.supermarketposbackend.enums;

/**
 * xác định loại chứng từ liên quan tới movement của sản phẩm
  */
public enum MovementReferenceType {
    OPENING_BALANCE, // Nguồn thay đổi là khai báo tồn khi khởi tạo product
    PURCHASE_RECEIPT, // Từ phiếu nhập hàng
    SALE_ORDER, //Hóa đơn
    SALE_RETURN, // Phiếu khách trả hàng
    PURCHASE_RETURN, // Phiếu trả hàng nhà cung cấp
    STOCKTAKE, // Phiếu kiểm kê
    DAMAGE_NOTE, //Phiếu xác định hàng hỏng hoặc hết hạn
    MANUAL_ADJUSTMENT, //Phiết điều chỉnh thủ công
    UNIT_CONVERSION, // Từ thao tác bóc hàng từ thùng sang đơn vị base

}
    