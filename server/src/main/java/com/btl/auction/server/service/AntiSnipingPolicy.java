package com.btl.auction.server.service;

public record AntiSnipingPolicy(long windowMs, long extensionMs) {//Một record(bất biến) đóng gói cửa sổ giây cuối và thời gian gia hạn thêm
    public AntiSnipingPolicy {//Hàm khởi tạo rút gọn cảu record(khi biên dịch sẽ tự chèn 2 tham số trên và tự gán this)
        if (windowMs < 0 || extensionMs < 0 || (windowMs == 0) != (extensionMs == 0)) {//đk: cấm tg âm và cả 2 đều = 0(tắt tính năng) hoặc cùng dương(bật tính năng)
            throw new IllegalArgumentException("Window and extension must both be positive or zero");
        }
    }

    public static AntiSnipingPolicy disabled() {
        return new AntiSnipingPolicy(0, 0);
    }//Tắt tính năng

    public long endAfterAcceptedBid(long now, long end) {
        if (windowMs == 0 || now >= end || now < end - windowMs) {
            return end;//3 đk bỏ qua: tính năng tắt(windowMs==0) || phiên đã hết giờ || chưa đến thời gian cửa sổ giây cuối
        }
        return Math.addExact(end, extensionMs);
        //Nếu thỏa mãn đk gia hạn thì chạy Math.addExact để cộng thêm thời gian(ko dùng + tránh tràn số(overflow) và tránh tg quay vòng thành số âm)
    }
}
