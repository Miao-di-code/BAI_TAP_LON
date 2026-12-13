package com.btl.auction.server.event;

import com.btl.auction.common.protocol.EventMessage;

//MTK: Observer
@FunctionalInterface//đánh dấu interface này chỉ có duy nhất 1 hàm trừu tượng(thêm hàm sẽ báo lỗi/bên gọi theo dõi có thể truyền gọn vào Lambda)
public interface AuctionListener {//Vai trò Observer
    void onAuctionEvent(EventMessage event);
}//Là 1 "hợp đồng" bất kì ai muốn nhận tin thì đều phải tự Override hàm trên
