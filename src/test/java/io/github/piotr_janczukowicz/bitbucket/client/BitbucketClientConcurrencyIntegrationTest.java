package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.http.testsupport.AbstractConcurrencyIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;

class BitbucketClientConcurrencyIntegrationTest extends AbstractConcurrencyIntegrationTest<BitbucketClient> {

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.CLOUD;
    }
}
