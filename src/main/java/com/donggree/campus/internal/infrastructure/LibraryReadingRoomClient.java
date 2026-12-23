package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.ReadingRoomClient;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.ReadingRoom.Library;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 도서관 누리집이 로그인 없이 보여주는 열람실 좌석 현황. 고양의 바이오약학도서관은 뺀다. */
@Component
@RequiredArgsConstructor
public class LibraryReadingRoomClient implements ReadingRoomClient {

    private static final String URL =
            "https://lib.dongguk.edu/pyxis-api/1/seat-rooms?smufMethodCode=PC&branchGroupId=1";
    private static final int SEOUL_BRANCH_ID = 1;
    // 누리집은 법학도서관도 중앙도서관 소속으로 주고 열람실 종류로만 구분한다.
    private static final int LAW_ROOM_TYPE_ID = 16;

    private final CampusHttp http;
    private final ObjectMapper objectMapper;

    @Override
    public List<ReadingRoom> fetch() {
        try {
            JsonNode rooms = objectMapper.readTree(http.get(URL)).path("data").path("list");
            List<ReadingRoom> result = new ArrayList<>();
            for (JsonNode room : rooms) {
                if (room.path("branch").path("id").asInt() != SEOUL_BRANCH_ID) continue;
                JsonNode seats = room.path("seats");
                result.add(new ReadingRoom(
                        room.path("roomType").path("id").asInt() == LAW_ROOM_TYPE_ID ? Library.LAW : Library.CENTRAL,
                        room.path("name").asText(),
                        room.path("floor").asInt(),
                        seats.path("available").asInt(),
                        seats.path("total").asInt()));
            }
            if (result.isEmpty()) throw new IllegalStateException("열람실 목록이 비었습니다.");
            return List.copyOf(result);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
