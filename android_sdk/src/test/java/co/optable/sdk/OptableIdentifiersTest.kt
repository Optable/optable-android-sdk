package co.optable.sdk

import co.optable.sdk.core.IdentifiersEncoder
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.security.MessageDigest
import java.util.*

class OptableIdentifiersTest {

    private lateinit var identifiersEncoder: IdentifiersEncoder

    @Before
    fun setUp() {
        identifiersEncoder = IdentifiersEncoder()
    }

    @Test
    fun `encode empty list`() {
        val ids = emptyList<OptableIdentifier>()
        val actual = identifiersEncoder.encode(ids)
        assertEquals(emptyList<String>(), actual)
    }

    @Test
    fun `encode email`() {
        val email = "  John.DOE+test@example.COM  "
        val ids = listOf(OptableIdentifier.Email(email))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("e:${sha256(normalize(email))}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode phoneNumber`() {
        val phone = " +1  (555)  123  45 67 "
        val ids = listOf(OptableIdentifier.PhoneNumber(phone))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("p:${sha256(normalize(phone))}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode hem`() {
        val email = "  John.DOE+test@example.COM  "
        val hem = sha256(normalize(email))

        // Supplying the hash must match hashing the plaintext ourselves.
        assertEquals(
            identifiersEncoder.encode(listOf(OptableIdentifier.Email(email))),
            identifiersEncoder.encode(listOf(OptableIdentifier.Hem(hem)))
        )
        assertEquals(
            listOf("e:$hem"),
            identifiersEncoder.encode(listOf(OptableIdentifier.Hem("  ${hem.uppercase(Locale.ROOT)}  ")))
        )
    }

    @Test
    fun `encode hashedPhoneNumber`() {
        val phone = " +1  (555)  123  45 67 "
        val hash = sha256(normalize(phone))

        assertEquals(
            identifiersEncoder.encode(listOf(OptableIdentifier.PhoneNumber(phone))),
            identifiersEncoder.encode(listOf(OptableIdentifier.HashedPhoneNumber(hash)))
        )
    }

    @Test
    fun `encode drops hashed values that are not a SHA-256`() {
        val hem = sha256("john.doe@example.com")

        listOf(
            "john.doe@example.com", // plaintext must never reach the wire
            "",
            hem.dropLast(1),        // too short
            hem + "a",              // too long
            hem.dropLast(1) + "z"   // not hex
        ).forEach { value ->
            assertEquals(
                "expected $value to be dropped",
                emptyList<String>(),
                identifiersEncoder.encode(listOf(OptableIdentifier.Hem(value)))
            )
        }
    }

    @Test
    fun `encode postalCode`() {
        val postal = " 12 3 45 "
        val ids = listOf(OptableIdentifier.PostalCode(postal))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("z:${normalize(postal)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode ipv4Address`() {
        val ipv4 = " 192.168. 0. 1 "
        val ids = listOf(OptableIdentifier.IPv4(ipv4))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("i4:${removeWhitespaces(ipv4)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode ipv6Address`() {
        val ipv6 = " 2001:DB8:: 1 "
        val ids = listOf(OptableIdentifier.IPv6(ipv6))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("i6:${normalize(ipv6)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode appleIdfa`() {
        val idfa = " A1B2C3D4-E5F6-7890-ABCD-EF0123456789 "
        val ids = listOf(OptableIdentifier.AppleIdfa(idfa))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("a:${normalize(idfa)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode googleGaid`() {
        val gaid = " 38400000-8cf0-11bd-b23e-10b96e40000d "
        val ids = listOf(OptableIdentifier.GoogleGaid(gaid))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("g:${normalize(gaid)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode rokuRida`() {
        val rida = " ROKU-RIDA- 123 "
        val ids = listOf(OptableIdentifier.RokuRida(rida))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("r:${normalize(rida)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode samsungTifa`() {
        val tifa = " TIFA  ABC "
        val ids = listOf(OptableIdentifier.SamsungTifa(tifa))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("s:${normalize(tifa)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode amazonFireAfai`() {
        val afai = " AFAI  XYZ "
        val ids = listOf(OptableIdentifier.AmazonFireAfai(afai))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("f:${normalize(afai)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode netId`() {
        val netId = " net id  123 "
        val ids = listOf(OptableIdentifier.NetId(netId))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("n:${removeWhitespaces(netId)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode id5`() {
        val id5 = " id5   token "
        val ids = listOf(OptableIdentifier.ID5(id5))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("id5:${removeWhitespaces(id5)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode utiq`() {
        val utiq = " UTIQ  VALUE "
        val ids = listOf(OptableIdentifier.Utiq(utiq))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("utiq:${normalize(utiq)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode optable vid`() {
        val vid = "  vid value  "
        val ids = listOf(OptableIdentifier.OptableVID(vid))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("v:${removeWhitespaces(vid)}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode custom with index`() {
        val c1 = "  custom one  "
        val ids = listOf(OptableIdentifier.Custom(1, c1))
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("c1:${c1.trim()}")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode custom without index, with index 0 and with a negative index`() {
        val ids = listOf(
            OptableIdentifier.Custom("plain"),
            OptableIdentifier.Custom(null, "null index"),
            OptableIdentifier.Custom(0, "zero index"),
            OptableIdentifier.Custom(-3, "negative index"),
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("c:plain", "c:null index", "c:zero index", "c3:negative index")
        assertEquals(expected, actual)
    }

    @Test
    fun `drop identifiers that are empty after normalization`() {
        val ids = listOf(
            OptableIdentifier.Email(""),
            OptableIdentifier.Email("   "),
            OptableIdentifier.PhoneNumber(" "),
            OptableIdentifier.PostalCode("   "),
            OptableIdentifier.IPv4(" "),
            OptableIdentifier.IPv6(" "),
            OptableIdentifier.AppleIdfa(" "),
            OptableIdentifier.GoogleGaid(" "),
            OptableIdentifier.RokuRida(" "),
            OptableIdentifier.SamsungTifa(" "),
            OptableIdentifier.AmazonFireAfai(" "),
            OptableIdentifier.NetId(" "),
            OptableIdentifier.ID5(" "),
            OptableIdentifier.Utiq(" "),
            OptableIdentifier.OptableVID(" "),
            OptableIdentifier.Custom(2, ""),
            OptableIdentifier.Hem(" "),
            OptableIdentifier.HashedPhoneNumber(""),
        )
        val actual = identifiersEncoder.encode(ids)
        assertEquals(emptyList<String>(), actual)
    }

    @Test
    fun `drop all-zero device advertising IDs`() {
        val zeros = "00000000-0000-0000-0000-000000000000"
        val ids = listOf(
            OptableIdentifier.AppleIdfa(zeros),
            OptableIdentifier.GoogleGaid(zeros),
            OptableIdentifier.RokuRida(zeros),
            OptableIdentifier.SamsungTifa(" $zeros "),
            OptableIdentifier.AmazonFireAfai(zeros.replace("-", "")),
        )
        val actual = identifiersEncoder.encode(ids)
        assertEquals(emptyList<String>(), actual)
    }

    @Test
    fun `drop an all-zero device GAID`() {
        val actual = identifiersEncoder.encode(emptyList(), "00000000-0000-0000-0000-000000000000")
        assertEquals(emptyList<String>(), actual)
    }

    @Test
    fun `keep device advertising IDs that only contain some zeros`() {
        val id = "00000000-0000-0000-0000-000000000001"
        val actual = identifiersEncoder.encode(listOf(OptableIdentifier.AppleIdfa(id)))
        assertEquals(listOf("a:$id"), actual)
    }

    @Test
    fun `encode raw`() {
        val ids = listOf(
            OptableIdentifier.Raw("raw:alreadyEncoded"),
            OptableIdentifier.Raw("custom:any")
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("raw:alreadyEncoded", "custom:any")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode raw with a known type like its typed identifier`() {
        val ids = listOf(
            OptableIdentifier.Raw("i4: 8.8.8.8 "),
            OptableIdentifier.Raw("i6:2001:DB8::1"),
            OptableIdentifier.Raw("z: AB 12"),
            OptableIdentifier.Raw("v: vid value "),
            OptableIdentifier.Raw("id5: ID5 Value "),
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("i4:8.8.8.8", "i6:2001:db8::1", "z:ab12", "v:vidvalue", "id5:ID5Value")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode raw custom types`() {
        val ids = listOf(
            OptableIdentifier.Raw("c: abc "),
            OptableIdentifier.Raw("c3: abc "),
            OptableIdentifier.Raw("c0:zero"),
            OptableIdentifier.Raw("c-2:negative"),
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("c:abc", "c3:abc", "c:zero", "c2:negative")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode raw email and phone only when they are already hashed`() {
        val hash = "da146c4d301ce4a9bf01c8384a5b2f8966b3ed853adf1ee08746be5703ebeebf"
        val ids = listOf(
            OptableIdentifier.Raw("e:jane@example.com"),
            OptableIdentifier.Raw(" E :jane@example.com"),
            OptableIdentifier.Raw("p:+15551234567"),
            OptableIdentifier.Raw("e: ${hash.uppercase()} "),
            OptableIdentifier.Raw("p:$hash"),
            OptableIdentifier.Raw("E:$hash"),
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("e:$hash", "p:$hash", "e:$hash")
        assertEquals(expected, actual)
    }

    @Test
    fun `encode raw with an unknown type as given, with the type trimmed and lowercased`() {
        val ids = listOf(
            OptableIdentifier.Raw("xyz:Some Value"),
            OptableIdentifier.Raw("xyz:a:b"),
            OptableIdentifier.Raw("cookie:abc"),
            OptableIdentifier.Raw(" XYZ :Upper Case Type"),
        )
        val actual = identifiersEncoder.encode(ids)
        val expected = listOf("xyz:Some Value", "xyz:a:b", "cookie:abc", "xyz:Upper Case Type")
        assertEquals(expected, actual)
    }

    @Test
    fun `drop malformed raw identifiers`() {
        val ids = listOf(
            OptableIdentifier.Raw("xyz"),
            OptableIdentifier.Raw(":abc"),
            OptableIdentifier.Raw("  :abc"),
            OptableIdentifier.Raw("xyz:"),
            OptableIdentifier.Raw("xyz:   "),
            OptableIdentifier.Raw("e:"),
            OptableIdentifier.Raw(":"),
            OptableIdentifier.Raw(""),
        )
        val actual = identifiersEncoder.encode(ids)
        assertEquals(emptyList<String>(), actual)
    }

    @Test
    fun `raw gaid matching the device gaid is deduped`() {
        val actual = identifiersEncoder.encode(listOf(OptableIdentifier.Raw("g:SAMEID")), "sameId")
        assertEquals(listOf("g:sameid"), actual)
    }

    @Test
    fun `custom gaid`() {
        val actual = identifiersEncoder.encode(listOf(OptableIdentifier.GoogleGaid("customId")))
        val expected = listOf("g:customid")
        assertEquals(expected, actual)
    }

    @Test
    fun `both gaids, send two`() {
        val actual = identifiersEncoder.encode(listOf(OptableIdentifier.GoogleGaid("customId")), "managerId")
        val expected = listOf("g:managerid", "g:customid")
        assertEquals(expected, actual)
    }

    @Test
    fun `both gaids equals, send only one`() {
        val actual = identifiersEncoder.encode(listOf(OptableIdentifier.GoogleGaid("sameid")), "sameId")
        val expected = listOf("g:sameid")
        assertEquals(expected, actual)
    }

    @Test
    fun `gaid from manager`() {
        val actual = identifiersEncoder.encode(emptyList(), "managerId")
        val expected = listOf("g:managerid")
        assertEquals(expected, actual)
    }

    @Test
    fun `gaid from manager null`() {
        val actual = identifiersEncoder.encode(emptyList(), null)
        assertEquals(emptyList<String>(), actual)
    }


    @Test
    fun `encode all fields, same values`() {
        val email = "john.doe+test@example.com"
        val phone = "+1(555)1234567"
        val postal = "12345"
        val ipv4 = "192.168.0.1"
        val ipv6 = "2001:db8::1"
        val idfa = "a1b2c3d4-e5f6-7890-abcd-ef0123456789"
        val gaid = "38400000-8cf0-11bd-b23e-10b96e40000d"
        val rida = "roku-rida-123"
        val tifa = "tifaabc"
        val afai = "afaixyz"
        val netId = "netid123"
        val id5 = "id5token"
        val utiq = "utiqvalue"
        val vid = "vidvalue"
        val c1 = "custom one"
        val raw1 = "raw:alreadyEncoded"
        val raw2 = "x:someRawValue"

        val ids = listOf(
            OptableIdentifier.Email(email),
            OptableIdentifier.PhoneNumber(phone),
            OptableIdentifier.PostalCode(postal),
            OptableIdentifier.IPv4(ipv4),
            OptableIdentifier.IPv6(ipv6),
            OptableIdentifier.AppleIdfa(idfa),
            OptableIdentifier.GoogleGaid(gaid),
            OptableIdentifier.RokuRida(rida),
            OptableIdentifier.SamsungTifa(tifa),
            OptableIdentifier.AmazonFireAfai(afai),
            OptableIdentifier.NetId(netId),
            OptableIdentifier.ID5(id5),
            OptableIdentifier.Utiq(utiq),
            OptableIdentifier.OptableVID(vid),
            OptableIdentifier.Custom(1, c1),
            OptableIdentifier.Raw(raw1),
            OptableIdentifier.Raw(raw2)
        )

        val actual = identifiersEncoder.encode(ids)

        val expected = listOf(
            "e:${sha256(email)}",
            "p:${sha256(phone)}",
            "z:$postal",
            "i4:$ipv4",
            "i6:$ipv6",
            "a:$idfa",
            "g:$gaid",
            "r:$rida",
            "s:$tifa",
            "f:$afai",
            "n:$netId",
            "id5:$id5",
            "utiq:$utiq",
            "v:$vid",
            "c1:$c1",
            raw1,
            raw2
        )

        assertEquals(expected.sorted(), actual.sorted())
    }

    @Test
    fun `encode all fields, different case and whitespaces`() {
        val ids = listOf(
            OptableIdentifier.Email("  John.DOE+test@example.COM  "),
            OptableIdentifier.PhoneNumber(" +1  (555)  123  45 67 "),
            OptableIdentifier.PostalCode(" 12 3 45 "),
            OptableIdentifier.IPv4(" 192.168. 0. 1 "),
            OptableIdentifier.IPv6(" 2001:DB8:: 1 "),
            OptableIdentifier.AppleIdfa(" A1B2C3D4-E5F6-7890-ABCD-EF0123456789 "),
            OptableIdentifier.GoogleGaid(" 38400000-8cf0-11bd-b23e-10b96e40000d "),
            OptableIdentifier.RokuRida(" ROKU-RIDA- 123 "),
            OptableIdentifier.SamsungTifa(" TIFA  ABC "),
            OptableIdentifier.AmazonFireAfai(" AFAI  XYZ "),
            OptableIdentifier.NetId(" net id  123 "),
            OptableIdentifier.ID5(" id5   token "),
            OptableIdentifier.Utiq(" UTIQ  VALUE "),
            OptableIdentifier.OptableVID("  vid value  "),
            OptableIdentifier.Custom(1, "  custom one  "),
            OptableIdentifier.Raw("raw:alreadyEncoded"),
            OptableIdentifier.Raw("x:someRawValue")
        )

        val actual = identifiersEncoder.encode(ids)

        val expected = listOf(
            "e:${sha256(normalize("  John.DOE+test@Example.COM  "))}",
            "p:${sha256(normalize(" +1  (555)  123  45 67 "))}",
            "z:${normalize(" 12 3 45 ")}",
            "i4:${removeWhitespaces(" 192.168. 0. 1 ")}",
            "i6:${normalize(" 2001:DB8:: 1 ")}",
            "a:${normalize(" A1B2C3D4-E5F6-7890-ABCD-EF0123456789 ")}",
            "g:${normalize(" 38400000-8cf0-11bd-b23e-10b96e40000d ")}",
            "r:${normalize(" ROKU-RIDA- 123 ")}",
            "s:${normalize(" TIFA  ABC ")}",
            "f:${normalize(" AFAI  XYZ ")}",
            "n:${removeWhitespaces(" net id  123 ")}",
            "id5:${removeWhitespaces(" id5   token ")}",
            "utiq:${normalize(" UTIQ  VALUE ")}",
            "v:${removeWhitespaces("  vid value  ")}",
            "c1:${"  custom one  ".trim()}",
            "raw:alreadyEncoded",
            "x:someRawValue"
        )

        assertEquals(expected.sorted(), actual.sorted())
    }

    private fun sha256(value: String): String {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun normalize(value: String): String =
        value.replace("\\s+".toRegex(), "").lowercase(Locale.ROOT)

    private fun removeWhitespaces(value: String): String =
        value.replace("\\s+".toRegex(), "")
}
