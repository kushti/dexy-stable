package dexy.chainutils

import java.io.ByteArrayOutputStream
import io.circe.parser.parse
import org.ergoplatform.ErgoAddressEncoder
import org.scalatest.FunSuite
import scorex.util.encode.{Base16, Base64}

class DexyGoldProfileSpec extends FunSuite {
  test("Gold asset constants and address prefixes follow the same manifest") {
    val manifests = Seq(
      (GoldNetwork.Mainnet, "75d7bfbfa6d165bfda1bad3e3fda891e67ccdcfc7b4410c1790923de2ccc9f7f"),
      (GoldNetwork.Testnet, "764eeeb81d8f6c566d7abae113ffe558ab86a4c10277800e958a017c86345c78"))
    val trees = manifests.map { case (profile, bankId) =>
      val contracts = new GoldContracts(profile)
      assert(contracts.defaultSubstitutionMap("bankNFT") == Base64.encode(Base16.decode(bankId).get))
      assert(Base16.encode(contracts.freeMintErgoTree.bytes).contains(bankId))
      val address = new ErgoAddressEncoder(profile.prefix).fromString(contracts.bankAddress).get
      assert(address.script.bytes.sameElements(contracts.bankErgoTree.bytes))
      contracts.bankAddress
    }
    assert(trees.distinct.size == 2)
  }

  test("Gold testnet placeholders cannot emit deployment requests") {
    intercept[IllegalArgumentException](DexyGoldSpec.main(Array("testnet")))
    intercept[IllegalArgumentException](DexyGoldSpec.main(Array.empty))
    intercept[IllegalArgumentException](new GoldContracts(GoldNetwork.Testnet).printRequests())
  }

  test("every Gold mainnet scan and deployment request parses as JSON") {
    val output = new ByteArrayOutputStream()
    Console.withOut(output) {
      DexyGoldSpec.main(Array("mainnet"))
    }
    val lines = output.toString("UTF-8").linesIterator.map(_.trim)
      .dropWhile(line => !(line.startsWith("===") && line.contains("Deployment requests"))).toVector
    val boundaries = lines.indices.filter(i => lines(i).startsWith("===") || lines(i).endsWith("request:")) :+ lines.size
    val labels = boundaries.zip(boundaries.tail).collect {
      case (start, end) if lines(start).endsWith("request:") =>
        val label = lines(start)
        val body = lines.slice(start + 1, end).mkString("\n")
        val json = parse(body).fold(error => fail(s"$label ${error.message}"), identity)
        assert(json.isArray || json.isObject, label)
        label
    }
    assert(labels.size == 31 && labels.distinct.size == 31)
    assert(labels.contains("LP contract deployment request:"))
  }
}
