package io.github.piotr_janczukowicz.test;

import java.net.URI;
import java.util.stream.Stream;

public final class TestHosts {

    public static final URI CLOUD = URI.create("https://api.bitbucket.org/2.0/");

    public static final URI DATA_CENTER = URI.create("https://bitbucket.example.test");

    private TestHosts() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static Stream<URI> apiBases() {
        return Stream.of(CLOUD, DATA_CENTER);
    }
}
