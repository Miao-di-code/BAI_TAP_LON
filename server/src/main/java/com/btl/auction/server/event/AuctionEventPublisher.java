package com.btl.auction.server.event;

import com.btl.auction.common.protocol.EventMessage;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

//MTK:Observer
public final class AuctionEventPublisher {//Vai trò Subject(Người phát tin)
    private static final Logger LOGGER = Logger.getLogger(AuctionEventPublisher.class.getName());//Nhật kí ghi cảnh báo nếu 1 ng nghe ném lỗi khi nhận sự kiện
    private static final class PendingEvents {//Lớp trong lớp.2 cái dưới luôn đi cặp với nhau,gom 2 biến thành 1 class nhỏ đặt private ngay trong AuctionEventPublisher
        //Để dùng cho biến state và bảng pending mà không cần tạo thêm file .java mới bên ngoài.
        private final ConcurrentLinkedQueue<EventMessage> queue = new ConcurrentLinkedQueue<>();//hàng đợi FIFO(vào trc ra trc) lưu các sk chờ gửi
        private final AtomicBoolean draining = new AtomicBoolean();//Mặc định: false. Là cờ đánh dấu có luồng nào đang xả hàng đợi ko
    }

    private final ConcurrentHashMap<Long, CopyOnWriteArrayList<AuctionListener>> listeners = new ConcurrentHashMap<>();
    //Bảng ghi nối Key(1 số Long) với VALUE(danh sách client) tương ứng.CopyOnWriteArrayList cho phép luồng đọc trên bản sao cũ ko lo bị văng khi có luồng khác chen
    private final ConcurrentHashMap<Long, PendingEvents> pending = new ConcurrentHashMap<>();//Bảng ghi nối 1 số Long với gói gồm queue và draining tương ứng

    //Nhét sự kiện vào hàng đợi(queue)
    public void enqueue(EventMessage event) {
        Objects.requireNonNull(event, "event");//Nếu event == Null ném lỗi ném NullPointerException kèm thông báo "event:
        pending.computeIfAbsent(event.auctionId()/*Lấy event.auctionID làm Key*/, ignored -> new PendingEvents()).queue.add(event);
        //computerIfAbsent: dùng Key tìm PendingEvent, chưa có thì tạo cái mới(tham số 2 đang làm việc này)
        //new PendingEvent ko cần Key để tạo ra nhưng lambda ở đây là một Function<K, V> buộc có tham số đầu vào nên ta cần ignored
    }

    //Rút từng sự kiện trong hàng đợi ra đưa tới publish
    public void drain(long auctionId) {
        PendingEvents state = pending.get(auctionId);//Lấy auctionId làm key
        if (state == null || !state.draining.compareAndSet(false, true)) {
            return;//ko có sk(state ==null) hoặc ko chiếm đc cờ(comparedAndSet là lệnh chỉnh cờ thành True nếu thấy nó là False)thì dừng lại;
        }
        for (;;) {//for(;;) : Một vòng lặp vô tận xử lý htg đua dữ liệu
            try {
                EventMessage event;
                while ((event = state.queue.poll()) != null) {//Lấy và xóa ptu đầu tiên của hàng đợi hết rồi thì trả null kết thúc vòng lặp
                    publish(event);
                }
            } finally {
                state.draining.set(false);//chỉnh lại cờ ngay cả khi có ngoại lệ bất ngờ,tránh khóa chết hàng đợi cảu phiên
            }
            if (state.queue.isEmpty() || !state.draining.compareAndSet(false, true)) {
                return;//Ktra lại xem trong thời điểm luồng đang chỉnh True về False có luồng naò khác thêm sk rồi drain nhưng thấy cờ True nên dừng không
                //Nếu có sót tin như trên thì luồng đó lại ktra tranh cờ và lại vào for nếu tranh được cờ và xả tin nốt
            }
        }
    }

    //Đăng kí người nghe
    public void subscribe(long auctionId, AuctionListener listener) {
        if (auctionId <= 0) {//chặn id ko hợp lệ
            throw new IllegalArgumentException("auctionId must be positive");
        }
        listeners.computeIfAbsent(auctionId, ignored -> new CopyOnWriteArrayList<>())//tìm có ds Copy chưa,chưa tạo cái mới
                .addIfAbsent(Objects.requireNonNull(listener, "listener"));//addIfAbsent: chỉ thêm nếu listener chưa có trg ds,tránh đk trùng nhận 2 tin
    }

    //Gỡ người nghe khỏi danh sách theo dõi
    public void unsubscribe(long auctionId, AuctionListener listener) {
        CopyOnWriteArrayList<AuctionListener> auctionListeners = listeners.get(auctionId);
        if (auctionListeners != null) {
            auctionListeners.remove(listener);//Xóa người nghe khỏi danh sách phiên.(remove này của Copy có double check)
            if (auctionListeners.isEmpty()) {
                listeners.remove(auctionId, auctionListeners);
                /*ConcurrentHashMap dùng bản 2 tham số remove(key, value):Chỉ xóa auctionId khỏi Map nếu và chỉ nếu danh sách đang nằm trong Map vẫn khớp với
                 auctionListeners này*/
                //Khi toàn bộ người nghe rời đi, auctionId này sẽ bị xóa khỏi listeners->giải phóng Ram,tránh giữ các phiên đấu giá cũ.
            }
        }
    }


    //Duyệt qua từng AuctionListener đã đk phiên đó và gọi onAuctionEvent để bắn tin tới từng client
    public void publish(EventMessage event) {
        Objects.requireNonNull(event, "event");
        CopyOnWriteArrayList<AuctionListener> auctionListeners = listeners.get(event.auctionId());
        if (auctionListeners != null) {
            for (AuctionListener listener : auctionListeners) {
                try {
                    listener.onAuctionEvent(event);
                } catch (RuntimeException ex) {
                    LOGGER.log(Level.WARNING, "Auction listener failed", ex);//Nếu có lỗi dòng log sẽ in ra màn theo đúng ctrúc và đối tượng lỗi(ex)
                }
            }
        }
    }
}
