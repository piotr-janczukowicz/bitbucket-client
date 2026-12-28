package io.github.piotr_janczukowicz.bitbucket.client;

/**
 * The kind of Bitbucket a client talks to. The flavor picks the API root, the JSON names, the paging and the Data
 * Center request rules.
 */
public enum BitbucketFlavor {
    /** Bitbucket Cloud, the service at {@code api.bitbucket.org}. */
    CLOUD,
    /** Bitbucket Data Center, an instance that the user runs. */
    DATA_CENTER
}
