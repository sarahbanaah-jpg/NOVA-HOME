package com.novahome.launcher;

import android.util.Base64;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

/**
 * Detached signature verifier for exact update-manifest bytes.
 * Public key format: Base64-encoded X.509 SubjectPublicKeyInfo EC key.
 * Signature format: raw ASN.1 DER ECDSA signature bytes.
 */
public final class SignedUpdateManifestVerifier {
    private SignedUpdateManifestVerifier(){}

    public static boolean verify(byte[] exactManifestBytes,byte[] signatureBytes,String publicKeyBase64)throws Exception{
        if(exactManifestBytes==null||exactManifestBytes.length==0||exactManifestBytes.length>262144)
            throw new IllegalArgumentException("Manifest size is invalid.");
        if(signatureBytes==null||signatureBytes.length==0||signatureBytes.length>1024)
            throw new IllegalArgumentException("Signature size is invalid.");
        if(publicKeyBase64==null||publicKeyBase64.trim().isEmpty())
            throw new IllegalArgumentException("Update verification key is not configured.");
        byte[] encodedKey=Base64.decode(publicKeyBase64,Base64.DEFAULT);
        java.security.PublicKey publicKey=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(encodedKey));
        Signature verifier=Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(publicKey);
        verifier.update(exactManifestBytes);
        return verifier.verify(signatureBytes);
    }
}
