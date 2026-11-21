package br.com.caderninho.ferramentas;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.util.Base64;
import nl.martijndwars.webpush.Utils;
import org.bouncycastle.jce.ECNamedCurveTable;
import org.bouncycastle.jce.interfaces.ECPrivateKey;
import org.bouncycastle.jce.interfaces.ECPublicKey;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

/**
 * Programa avulso: gera um par de chaves VAPID para as notificações push.
 * Rodar uma vez e guardar o resultado nas variáveis de ambiente VAPID_PUBLIC_KEY e VAPID_PRIVATE_KEY.
 *
 * <pre>./mvnw -q compile exec:java -Dexec.mainClass=br.com.caderninho.ferramentas.GerarChavesVapid</pre>
 * ou pela IDE (botão "Run" no main).
 */
public final class GerarChavesVapid {

    private GerarChavesVapid() {
    }

    public static void main(String[] args) throws Exception {
        Security.addProvider(new BouncyCastleProvider());
        KeyPairGenerator gerador = KeyPairGenerator.getInstance("ECDH", BouncyCastleProvider.PROVIDER_NAME);
        gerador.initialize(ECNamedCurveTable.getParameterSpec("prime256v1"));
        KeyPair par = gerador.generateKeyPair();

        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
        System.out.println("VAPID_PUBLIC_KEY=" + base64.encodeToString(Utils.encode((ECPublicKey) par.getPublic())));
        System.out.println("VAPID_PRIVATE_KEY=" + base64.encodeToString(Utils.encode((ECPrivateKey) par.getPrivate())));
    }
}
