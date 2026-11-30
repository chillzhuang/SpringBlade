/**
 * Copyright (c) 2018-2099, Chill Zhuang 庄骞 (bladejava@qq.com).
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springblade.gateway.utils;

import org.bouncycastle.asn1.gm.GMNamedCurves;
import org.bouncycastle.asn1.x9.X9ECParameters;
import org.bouncycastle.crypto.engines.SM2Engine;
import org.bouncycastle.crypto.params.ECDomainParameters;
import org.bouncycastle.crypto.params.ECPrivateKeyParameters;
import org.bouncycastle.util.encoders.Hex;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 令牌头 SM2 解密：crypto 前缀的令牌由前端以认证公钥加密，网关以私钥还原后再做 JWT 校验，
 * 与登录密码共用同一套密钥。密文为 hex 串，按 C1C2C3 顺序；前端省略未压缩点标识 04，解密前补齐
 *
 * @author Chill
 */
public class JwtCrypto {

	public static final String BLADE_AUTH_PUBLIC_KEY = "blade.auth.public-key";
	public static final String BLADE_AUTH_PRIVATE_KEY = "blade.auth.private-key";

	private static final String ENCRYPT_PREFIX = "04";
	/**
	 * 密文形态：可省 04 前缀，C1 与 C3 固定 96 字节，C2 至少 1 字节
	 */
	private static final Pattern CIPHER_PATTERN = Pattern.compile("^(?:04)?[0-9a-fA-F]{194,}$");
	private static final ECDomainParameters DOMAIN_PARAMS;

	static {
		X9ECParameters spec = GMNamedCurves.getByName("sm2p256v1");
		DOMAIN_PARAMS = new ECDomainParameters(spec.getCurve(), spec.getG(), spec.getN(), spec.getH());
	}

	/**
	 * 解密令牌
	 *
	 * @param cipherHex  密文
	 * @param publicKey  公钥
	 * @param privateKey 私钥
	 * @return 令牌，密钥缺失或密文无效时为空
	 */
	@Nullable
	public static String decryptToString(@Nullable String cipherHex, @Nullable String publicKey, @Nullable String privateKey) {
		if (!StringUtils.hasText(publicKey) || !StringUtils.hasText(privateKey) || !isCipherText(cipherHex)) {
			return null;
		}
		// 私钥是无符号整数，最高位为 1 的标准 32 字节编码按有符号解析会得到负数
		ECPrivateKeyParameters key = new ECPrivateKeyParameters(new BigInteger(1, Hex.decode(privateKey)), DOMAIN_PARAMS);
		// 以 04 开头的密文无法区分是未压缩点标识还是省略标识后恰为 04 的 x 坐标首字节，先按前者解密，失败再按后者补齐重试
		boolean prefixed = StringUtils.startsWithIgnoreCase(cipherHex, ENCRYPT_PREFIX);
		String token = decrypt(prefixed ? cipherHex : ENCRYPT_PREFIX + cipherHex, key);
		if (token == null && prefixed) {
			token = decrypt(ENCRYPT_PREFIX + cipherHex, key);
		}
		return StringUtils.hasText(token) ? token : null;
	}

	@Nullable
	private static String decrypt(String cipherHex, ECPrivateKeyParameters key) {
		byte[] cipher = Hex.decode(cipherHex);
		try {
			SM2Engine engine = new SM2Engine(SM2Engine.Mode.C1C2C3);
			engine.init(false, key);
			return new String(engine.processBlock(cipher, 0, cipher.length), StandardCharsets.UTF_8);
		} catch (Exception decryptException) {
			// 密文来自客户端，C3 校验不符、C1 非法等任何解密失败均按无效密文处理
			return null;
		}
	}

	private static boolean isCipherText(@Nullable String cipherHex) {
		return cipherHex != null && cipherHex.length() % 2 == 0 && CIPHER_PATTERN.matcher(cipherHex).matches();
	}

}
