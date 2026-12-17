package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.http.testsupport.AbstractCallerIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;

class BitbucketCloudCallerIntegrationTest extends AbstractCallerIntegrationTest<BitbucketClient> {

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.CLOUD;
    }
}
