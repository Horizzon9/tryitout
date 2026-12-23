package com.ufuk.tryitout.testworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderedWriterTest {
    @Test
    void aReadSeesEveryWriteBeforeIt() throws IOException {
        OrderedWriter writer = new OrderedWriter("test");
        List<Integer> done = Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < 200; i++) {
            int n = i;
            writer.later(() -> done.add(n));
        }
        assertEquals(200, writer.call(done::size));
        for (int i = 0; i < 200; i++) {
            assertEquals(i, done.get(i));
        }
    }

    @Test
    void errorsReachTheCallerAndTheThreadGoesOn() throws IOException {
        OrderedWriter writer = new OrderedWriter("test");
        IOException thrown = assertThrows(IOException.class, () -> writer.call(() -> {
            throw new IOException("disk");
        }));
        assertEquals("disk", thrown.getMessage());
        assertThrows(IOException.class, () -> writer.call(() -> {
            throw new IllegalStateException("bug");
        }));
        writer.later(() -> {
            throw new IllegalStateException("a job that does not handle its error");
        });
        assertEquals("still there", writer.call(() -> "still there"));
        List<String> done = Collections.synchronizedList(new ArrayList<>());
        writer.later(() -> done.add("last"));
        writer.drain();
        assertTrue(done.contains("last"));
    }
}
