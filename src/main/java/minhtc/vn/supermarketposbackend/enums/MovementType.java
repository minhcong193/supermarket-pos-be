package minhtc.vn.supermarketposbackend.enums;

public enum MovementType {
    OPENING_STOCK,//Tồn đầu kì chỉ tạo duy nhất khi tạo mới sản phẩm
    PURCHASE_IN,// Tăng tồn kho do nhập hàng
    SALE_OUT,// Giảm do bán hàng
    SALE_RETURN_IN,// Tăng tồn khi khách hàng trả lại hàng
    PURCHASE_RETURN_OUT,// Giảm tồn kho khi trả lại hàng cho nhà cung cấp
    STOCKTAKE_IN, // Kiểm kê thực tế nhiều hơn trên hệ thống
    STOCKTAKE_OUT, // KIỂM KỂ thực tế ít hơn trên hệ thống
    DAMAGE_OUT, // Giảm tồn do hỏng, hết hạn
    MANUAL_IN, // Điều chỉnh tăng thủ công
    MANUAL_OUT, // Điều chỉnh giảm thủ công
    SALE_CANCEL_IN, // Hủy hóa đơn khi đã tạo hóa đơn thành công và movement SALE_OUT
}
