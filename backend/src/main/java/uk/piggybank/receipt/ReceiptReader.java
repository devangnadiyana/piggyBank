package uk.piggybank.receipt;

/**
 * Something that can read a photo of a receipt.
 *
 *   AnthropicReceiptReader  the real one: a vision model reads the photo
 *   SampleReceiptReader     an offline stand-in that always returns the same small Tesco shop
 *
 * ProviderConfig picks which one runs.
 */
public interface ReceiptReader {

    /**
     * @param image     the photo's bytes
     * @param mediaType "image/jpeg", "image/png", "image/webp" or "image/gif"
     */
    ReadReceipt read(byte[] image, String mediaType);
}
