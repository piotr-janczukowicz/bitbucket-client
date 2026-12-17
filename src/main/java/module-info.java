// The modules that get the internal package are not on this module's path.
@SuppressWarnings("module")
module io.github.piotr_janczukowicz.bitbucketclient {
    requires transitive tools.jackson.databind;
    requires org.jspecify;
    requires transitive common.http;

    exports io.github.piotr_janczukowicz.bitbucket.client;
    exports io.github.piotr_janczukowicz.bitbucket.client.exception;
    exports io.github.piotr_janczukowicz.bitbucket.client.ratelimit;
    exports io.github.piotr_janczukowicz.bitbucket.client.internal to
            io.github.piotr_janczukowicz.bitbucketcloudrestclient,
            io.github.piotr_janczukowicz.bitbucketdatacenterrestclient;
    exports io.github.piotr_janczukowicz.bitbucket.json;
    exports io.github.piotr_janczukowicz.bitbucket.pagination;
}
