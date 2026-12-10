package simulation

import org.scalatest.{FunSuite, Matchers}

class DexySimulationSpec extends FunSuite with Matchers {

  test("ergIntervention caps ERG spent at 1% of bank reserves when required amount exceeds bank.E / 100") {
    val bank = Bank(E = 10000.0, O = 5000.0)
    val lp = LiquidityPool(erg = 1000.0, usd = 4000.0)
    val oracle = Time(p = 1.0, epoch = 1L)

    // Exact ERG needed to bring poolPrice from 4.0 to 1.0 is sqrt(1000 * 4000 / 1) - 1000 = 1000.0,
    // which exceeds bank.E / 100 = 100.0.
    val (newBank, newPool) = Functions.ergIntervention(bank, lp, oracle)

    newBank.E shouldBe 9900.0 +- 1e-9
    newBank.O shouldBe bank.O
    newPool.erg shouldBe 1100.0 +- 1e-9
    newPool.usd shouldBe (4000000.0 / 1100.0) +- 1e-9
    (newPool.erg * newPool.usd) shouldBe (lp.erg * lp.usd) +- 1e-6
  }

  test("ergIntervention spends exact required ERG when strictly between 0 and bank.E / 100") {
    val bank = Bank(E = 100000.0, O = 5000.0)
    val lp = LiquidityPool(erg = 1000.0, usd = 1210.0)
    val oracle = Time(p = 1.0, epoch = 1L)

    // Exact ERG needed is sqrt(1000 * 1210 / 1) - 1000 = 100.0, below bank.E / 100 = 1000.0.
    val (newBank, newPool) = Functions.ergIntervention(bank, lp, oracle)

    newBank.E shouldBe 99900.0 +- 1e-9
    newBank.O shouldBe bank.O
    newPool.erg shouldBe 1100.0 +- 1e-9
    newPool.usd shouldBe 1100.0 +- 1e-9
    newPool.poolPrice shouldBe oracle.p +- 1e-9
  }

  test("ergIntervention clamps ERG spent to 0 when pool price is at or below oracle price") {
    val bank = Bank(E = 10000.0, O = 5000.0)
    val lp = LiquidityPool(erg = 1000.0, usd = 1000.0)

    for (oraclePrice <- Seq(1.0, 2.0)) {
      val (newBank, newPool) = Functions.ergIntervention(bank, lp, Time(oraclePrice, epoch = 1L))
      newBank shouldBe bank
      newPool shouldBe lp
    }
  }

  test("ergIntervention spends 0 when bank ERG reserve is empty") {
    val bank = Bank(E = 0.0, O = 5000.0)
    val lp = LiquidityPool(erg = 1000.0, usd = 4000.0)
    val oracle = Time(p = 1.0, epoch = 1L)

    val (newBank, newPool) = Functions.ergIntervention(bank, lp, oracle)

    newBank shouldBe bank
    newPool shouldBe lp
  }
}
