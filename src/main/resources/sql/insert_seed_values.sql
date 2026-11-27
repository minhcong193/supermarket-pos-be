INSERT INTO actions (code, name, description)
VALUES
    ('view',   'Xem',      'Xem danh sách hoặc thông tin chi tiết'),
    ('create', 'Tạo',      'Tạo mới dữ liệu'),
    ('update', 'Cập nhật', 'Thay đổi dữ liệu hoặc trạng thái'),
    ('delete', 'Xóa',      'Xóa, hủy hoặc ngừng sử dụng'),
    ('import', 'Nhập file','Nhập dữ liệu từ Excel hoặc CSV'),
    ('export', 'Xuất file','Xuất dữ liệu ra Excel hoặc CSV')
ON CONFLICT (code) DO NOTHING;

INSERT INTO roles (
    code,
    name,
    description,
    active,
    is_system,
    created_by
)
VALUES
    (
        'ADMIN',
        'Admin',
        'Toàn quyền hệ thống, quản lý nhân viên, vai trò và cấu hình cửa hàng',
        TRUE,
        TRUE,
        'SYSTEM'
    ),
    (
        'MANAGER',
        'Quản lý cửa hàng',
        'Quản lý vận hành, nhân viên, hàng hóa, kho và báo cáo',
        TRUE,
        TRUE,
        'SYSTEM'
    ),
    (
        'CASHIER',
        'Thu ngân',
        'Bán hàng tại quầy, quản lý ca, đơn hàng, trả hàng và khách hàng',
        TRUE,
        TRUE,
        'SYSTEM'
    ),
    (
        'WAREHOUSE_STAFF',
        'Nhân viên kho',
        'Nhập hàng, kiểm kê, quản lý tồn kho và xuất hủy',
        TRUE,
        TRUE,
        'SYSTEM'
    )
ON CONFLICT (code) DO NOTHING;