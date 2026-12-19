package dexy.chainutils

import java.io.ByteArrayOutputStream
import io.circe.parser.parse
import org.scalatest.FunSuite

class UseProfileSpec extends FunSuite {
  test("USE deployment omits dev emission") {
    assert(!UseSpec.nftDictionary.contains("gortDevEmissionNFT"))
    val stdout = new ByteArrayOutputStream()
    val stderr = new ByteArrayOutputStream()
    Console.withOut(stdout) {
      Console.withErr(stderr) {
        UseSpec.main(Array.empty)
      }
    }
    val requests = stdout.toString("UTF-8")
    assert(requests.contains("LP contract deployment request"))
    assert(!requests.toLowerCase(java.util.Locale.ROOT).contains("dev emission"))
    assert(!requests.contains(""" "tokenId": "" """.trim))
  }

  test("USE LP diagnostics go to stderr and every USE scan and deployment request parses as JSON") {
    val stdout = new ByteArrayOutputStream()
    val stderr = new ByteArrayOutputStream()
    Console.withOut(stdout) {
      Console.withErr(stderr) {
        UseSpec.main(Array("mainnet"))
      }
    }
    val errText = stderr.toString("UTF-8")
    assert(errText.contains("useToPut:"))
    assert(errText.contains("lpToTake:"))

    val outText = stdout.toString("UTF-8")
    assert(!outText.contains("useToPut:"))
    assert(!outText.contains("lpToTake:"))

    val lines = outText.linesIterator.map(_.trim)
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
    assert(labels.size == 29 && labels.distinct.size == 29)
    assert(labels.contains("LP contract deployment request:"))
  }
}
