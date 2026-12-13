package com.btl.auction.server.service;

import com.btl.auction.common.dto.AutoBidDto;
import java.util.Comparator;
import java.util.List;

public final class AutoBidCalculator {
    //Đây là 1 Utility class(lớp tiện ích thuần hàm static).Cấm kế thừa(final class) và cấm new(private constructor). Giống Math
    //Lý do dùng: bản chất nó là tính toán không cần lưu trạng thái(mọi dữ liệu sẽ đc chuyền qua next), và đảm bảo an toàn đa luồng

    public record Decision(AutoBidDto bidder, long amountVnd) {
    }//Hộp chứa kết quả trả về

    private AutoBidCalculator() {
    }

    public static Decision next(List<AutoBidDto> configurations, long price, Long leaderId) {  //Long để có thể nhận giá trị null
        List<AutoBidDto> ranked = configurations.stream().sorted(
                //stream là tính năng từ java8. Nó là 1 đường ống(Pipeline) đưa từng phần tử AutoBidDto lần lượt đi qua các công đoạn phía sau
                //sorted :là công đoạn sắp xếp.Gom tất cả các AutoBidDto ở trên vào mảng tạm, rồi sắp xếp theo tiêu chí mà ta đưa nó trong ngoặc
                Comparator.comparingLong(AutoBidDto::maxBidVnd).reversed()
                        //Comparator.comparingLong: tạo ra tiêu chí so sánh các con số kiểu long,mặc định xếp tăng dần.
                        // Nhưng ta cần maxBidVnd đứng đầu nên ta đảo ngược tiêu chí lại(reversed)
                        .thenComparingLong(AutoBidDto::createdAtEpochMs)
                        //Tiêu chí phụ chỉ chạy khi tiêu chí trên bằng nhau: tiêu chí so sánh createdAtEpochMs theo tăng dần(ai cài sớm hơn thắng) miligiây
                        .thenComparingLong(AutoBidDto::id)).toList();
                        //Tiêu chí phụ so id ai bé hơn thắng-id bé hơn chứng tỏ vào hàng đợi sớm hơn(micro giây) (ko lo trùng id do có khóa Reentranlock)
                        //toList: Gom tất cả các AutoBidDto đã sắp xếp ở trên vào 1 List gán vào biến ranked
        if (ranked.isEmpty()) {
            return null; //TH: ko ai cài auto->đưa null luôn(Bên AuctionService nhận null thì sẽ dừng AutoBid)
        }//Lý do cần: mỗi khi có ai đó đặt giá = tay thì AuctionService sẽ tự động đá sang next() để xem có ai để auto ko.Nếu ko có ai thì sẽ trả null ở đây
        AutoBidDto winner = ranked.get(0);
        if (winner.maxBidVnd() <= price) {//Lấy ông đặt Auto cao nhất ra mà bên ngoài có ông đặt giá tay price cao hơn thì cũng trả về null
            return null;
        }
        long rivalMax = ranked.size() > 1 ? ranked.get(1).maxBidVnd() : 0; //Lấy trần của người top 2
        if (leaderId != null && leaderId == winner.bidderUserId() && rivalMax <= price) {
            return null;//Ktra phiên có người dẫn đầu chưa, người đấy có phải winner ko và người top 2 có giá cao hơn giá hiện tại ko->Tmdk thì ko cần chạy auto nữa(null)
        }
        long needed = saturatedAdd(Math.max(price, rivalMax), winner.incrementVnd());
        //saturatedAdd:hàm ở dưới. Math.max: trả về cái lớn hơn. winner.incrementVnd: hàm getter của AutoBidDto lấy về bước giá
        long amount = Math.min(winner.maxBidVnd(), needed);
        //Math.min: trả về số bé hơn. winner.maxBidVnd: getter lấy trần -> tránh đặt lố số tiền mà người cài autoBid cài.
        return amount > price ? new Decision(winner, amount) : null;
        //Ktra lần cuối nếu thỏa mãn thì gói vào Decision trả về cho AuctionService thực thi ko thì dừng auto(null)
    }

    private static long saturatedAdd(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }//Tránh tràn số: nếu 2 số cộng vào nhau lớn hơn LongMax thì sẽ kẹt lại ở LongMax(chuyển right sang vế phải để tránh chính phép ktra đó tràn số)
}
