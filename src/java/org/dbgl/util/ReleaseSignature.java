/*
 *  Copyright (C) 2026  mrmercy82 (DBGL Extended Edition, written with the help of AI)
 *  Part of a modified version of DBGL, Copyright (C) 2006-2025  Ronald Blankendaal
 *
 *  This program is free software; you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation; either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program; if not, write to the Free Software
 *  Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 */
package org.dbgl.util;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;


/**
 * alpha 59: whether the SHA-256 sums of a release were signed by the maintainer. The sums alone come from the same place as
 * the files: they tell a damaged download, not a release somebody else put there with the GitHub account. The key to sign
 * with is only on the computer of the maintainer; the public ones are in this program (release-keys.txt).
 * <p>
 * The signature is one of OpenSSH, made with "ssh-keygen -Y sign -n dbgl-release -f key SHA256SUMS.txt" (tools/sign-release.sh);
 * its format: PROTOCOL.sshsig of OpenSSH. Only Ed25519 keys.
 */
public final class ReleaseSignature {

	/** what the signature is for: one made for something else (a Git tag: "git") does not count */
	public static final String NAMESPACE = "dbgl-release";
	/** the file with the signature is named after the signed one */
	public static final String EXTENSION = ".sig";

	private static final String MAGIC = "SSHSIG", KEY_TYPE = "ssh-ed25519", BEGIN = "-----BEGIN SSH SIGNATURE-----", END = "-----END SSH SIGNATURE-----";
	/** what is before the 32 bytes of an Ed25519 key in the form Java reads (X.509) */
	private static final byte[] X509_ED25519 = {0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00};

	private ReleaseSignature() {
	}

	/** the public keys a release may be signed with, as in a file of SSH: "ssh-ed25519 AAAA... name"; none: nothing is checked */
	public static List<String> keys() {
		try (InputStream in = ReleaseSignature.class.getResourceAsStream("/release-keys.txt")) {
			return in == null ? List.of(): keysOf(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e); // never taken for "there are no keys"
		}
	}

	static List<String> keysOf(String text) {
		return text.lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
	}

	/** whether the text was signed with one of the keys, for this use; anything that is no such signature is a no */
	public static boolean verify(byte[] signed, String signature, String namespace, List<String> publicKeys) {
		try {
			int from = signature.indexOf(BEGIN), to = signature.indexOf(END);
			if ((from < 0) || (to < from))
				return false;
			ByteBuffer b = ByteBuffer.wrap(Base64.getMimeDecoder().decode(signature.substring(from + BEGIN.length(), to)));
			byte[] magic = new byte[MAGIC.length()];
			b.get(magic);
			if (!MAGIC.equals(new String(magic, StandardCharsets.US_ASCII)) || (b.getInt() != 1))
				return false;
			byte[] key = string(b);
			String use = new String(string(b), StandardCharsets.UTF_8);
			byte[] reserved = string(b);
			String hash = new String(string(b), StandardCharsets.US_ASCII);
			ByteBuffer sig = ByteBuffer.wrap(string(b));
			if (b.hasRemaining() || !use.equals(namespace) || !known(key, publicKeys))
				return false;
			String digest = switch (hash) {
				case "sha512" -> "SHA-512";
				case "sha256" -> "SHA-256";
				default -> null;
			};
			ByteBuffer k = ByteBuffer.wrap(key);
			if ((digest == null) || !KEY_TYPE.equals(new String(string(k), StandardCharsets.US_ASCII)) || !KEY_TYPE.equals(new String(string(sig), StandardCharsets.US_ASCII)))
				return false;
			byte[] raw = string(k);
			if (raw.length != 32)
				return false;
			ByteArrayOutputStream x509 = new ByteArrayOutputStream();
			x509.write(X509_ED25519);
			x509.write(raw);
			Signature check = Signature.getInstance("Ed25519");
			check.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(x509.toByteArray())));
			check.update(toSign(namespace, reserved, hash, MessageDigest.getInstance(digest).digest(signed)));
			return check.verify(string(sig));
		} catch (GeneralSecurityException | IOException | RuntimeException e) {
			return false; // cut off, no Base64, no key: no signature
		}
	}

	/** what is really signed: not the file, but its hash with what it is for */
	static byte[] toSign(String namespace, byte[] reserved, String hash, byte[] digest) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.write(MAGIC.getBytes(StandardCharsets.US_ASCII));
		for (byte[] part: new byte[][] {namespace.getBytes(StandardCharsets.UTF_8), reserved, hash.getBytes(StandardCharsets.US_ASCII), digest}) {
			out.writeInt(part.length);
			out.write(part);
		}
		return bytes.toByteArray();
	}

	private static boolean known(byte[] key, List<String> publicKeys) {
		for (String line: publicKeys) {
			String[] parts = line.split("\\s+");
			if ((parts.length >= 2) && parts[0].equals(KEY_TYPE) && Arrays.equals(key, Base64.getDecoder().decode(parts[1])))
				return true;
		}
		return false;
	}

	private static byte[] string(ByteBuffer b) {
		int length = b.getInt();
		if ((length < 0) || (length > b.remaining()))
			throw new IllegalArgumentException("cut off");
		byte[] result = new byte[length];
		b.get(result);
		return result;
	}
}
