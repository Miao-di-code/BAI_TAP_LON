package com.btl.auction.client.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.btl.auction.common.dto.AuctionDto;
import com.btl.auction.common.dto.ItemDto;
import com.btl.auction.common.model.AuctionStatus;
import com.btl.auction.common.model.ItemCategory;
import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.format.DateTimeParseException;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class UiTest {
    @Test
    void parsesUserInputAndRejectsInvalidDatesAndPrices() {
        String leapDay = "29/02/2024 12:00:00";
        assertEquals(leapDay, Ui.date(Ui.epoch(" " + leapDay + " ")));
        assertThrows(DateTimeParseException.class, () -> Ui.epoch("29/02/2025 12:00:00"));
        assertEquals(12_345L, Ui.positiveLong(" 12345 "));
        for (String input : new String[] {"0", "-1", "1.5", "9223372036854775808"}) {
            assertThrows(NumberFormatException.class, () -> Ui.positiveLong(input));
        }
    }

    @Test
    void mapsResponsePayloadAndShowsAuctionEvenWithoutProductMetadata() {
        AuctionDto auction = new AuctionDto(5, 4, 100, 200, 1_234, 7L, AuctionStatus.RUNNING);
        JsonObject payload = new JsonObject();
        payload.add("auction", new Gson().toJsonTree(auction));
        payload.add("absent", JsonNull.INSTANCE);
        assertEquals(auction, Ui.parse(payload, "auction", AuctionDto.class));
        assertNull(Ui.parse(payload, "absent", ItemDto.class));

        ItemDto item = new ItemDto(4, 2, ItemCategory.ART, "Tranh", "Mô tả", 1_000, "Tác giả");
        assertEquals("Tranh · ART · 1.234 VND · RUNNING", Ui.auctionSummary(auction, item));
        assertEquals("Sản phẩm #4 · 1.234 VND · RUNNING", Ui.auctionSummary(auction, null));
    }

    @Test
    void unwrapsNetworkFailuresWithFallbackForEmptyMessages() {
        assertEquals("Connection lost",
                Ui.rootMessage(new CompletionException(new IOException("Connection lost"))));
        assertEquals("Lỗi kết nối", Ui.rootMessage(new IOException()));
    }
}
