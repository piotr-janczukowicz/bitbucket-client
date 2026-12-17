package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.http.testsupport.AbstractRedirectIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;

class BitbucketCloudRedirectIntegrationTest extends AbstractRedirectIntegrationTest<BitbucketClient> {

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.CLOUD;
    }
}
