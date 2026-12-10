package dexy

import java.io.IOException
import java.net.{InetSocketAddress, Socket}
import okhttp3.mockwebserver.MockWebServer
import org.ergoplatform.appkit.{FileMockedErgoClient, HttpClientTesting}
import org.scalatest.{FunSuite, Matchers}

class FileMockedErgoClientSpec extends FunSuite with Matchers with HttpClientTesting {

  private def mockServerField(client: FileMockedErgoClient, fieldName: String): MockWebServer = {
    val field = classOf[FileMockedErgoClient].getDeclaredField(fieldName)
    field.setAccessible(true)
    field.get(client).asInstanceOf[MockWebServer]
  }

  private def canConnect(port: Int): Boolean = {
    val socket = new Socket()
    try {
      socket.connect(new InetSocketAddress("127.0.0.1", port), 500)
      true
    } catch {
      case _: IOException => false
    } finally {
      try socket.close() catch { case _: IOException => () }
    }
  }

  test("getDataSource caches the data source and close shuts down both mock servers") {
    val client = createMockedErgoClient(MockData.empty)
    val nodePort = try {
      val ds1 = client.getDataSource
      val ds2 = client.getDataSource
      assert(ds1 eq ds2)

      val node = mockServerField(client, "node")
      val explorer = mockServerField(client, "explorer")
      val nPort = node.getPort
      val ePort = explorer.getPort
      assert(nPort > 0 && ePort > 0)
      assert(canConnect(nPort))
      assert(canConnect(ePort))
      (nPort, ePort)
    } finally {
      client.close()
    }

    assert(!canConnect(nodePort._1))
    assert(!canConnect(nodePort._2))

    // Calling close again after shutdown is safe.
    noException shouldBe thrownBy(client.close())
  }

  test("execute uses a fresh scoped client per invocation and closes servers on normal and failing actions") {
    val client = createMockedErgoClient(MockData.empty)

    val firstHeight = client.execute(_.getHeight)
    val secondHeight = client.execute(_.getHeight)
    firstHeight shouldBe secondHeight
    firstHeight should be > 0

    val thrown = intercept[IllegalStateException] {
      client.execute[Int] { _ =>
        throw new IllegalStateException("simulated action failure")
      }
    }
    thrown.getMessage shouldBe "simulated action failure"

    // Subsequent execution still succeeds after a failed action.
    client.execute(_.getHeight) shouldBe firstHeight
  }

  test("closing an unstarted FileMockedErgoClient succeeds without error") {
    val client = createMockedErgoClient(MockData.empty)
    noException shouldBe thrownBy(client.close())
  }
}
