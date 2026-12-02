package com.donggree.fence.internal.application;

import com.donggree.fence.internal.application.exception.FenceErrorCode;
import com.donggree.fence.internal.domain.FenceGrid;
import com.donggree.global.apiPayload.exception.GeneralException;

/** FE가 보낸 한 줄 울타리 상태('0' 미정, '1' 울타리, '2' X)를 판 크기에 맞춰 해석한다. */
final class FenceStates {
    private FenceStates() {}

    static byte[] parse(String value, int size) {
        int edges = new FenceGrid(size).edgeCount();
        if (value == null || value.length() != edges) throw new GeneralException(FenceErrorCode.INVALID_STATE);
        byte[] state = new byte[edges];
        for (int i = 0; i < edges; i++) {
            char c = value.charAt(i);
            if (c < '0' || c > '2') throw new GeneralException(FenceErrorCode.INVALID_STATE);
            state[i] = (byte) (c - '0');
        }
        return state;
    }

    static boolean[] fences(byte[] state) {
        boolean[] fences = new boolean[state.length];
        for (int i = 0; i < state.length; i++) fences[i] = state[i] == 1;
        return fences;
    }
}
