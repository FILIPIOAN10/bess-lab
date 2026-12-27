package dev.besslab.modbus;

import static org.assertj.core.api.Assertions.assertThat;

import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.RegisterMap.Register;
import org.junit.jupiter.api.Test;

class CodecTest {

    private final RegisterMap pcs = RegisterMap.of("PCS");
    private final RegisterMap bms = RegisterMap.of("BMS");

    @Test
    void aNegativeNumberIsWrittenAsTheStandardSays() {
        Register power = pcs.get(701, "W"); // int16
        byte[] bytes = new byte[2];
        Codec.write(power, -5000, bytes, 0);
        assertThat(bytes).containsExactly(0xEC, 0x78); // 65536 - 5000 = 60536 = EC78
        assertThat(Codec.read(power, bytes, 0)).isEqualTo(-5000);
    }

    @Test
    void theHighPartOfALongNumberComesFirst() {
        Register wish = pcs.get(704, "WSet"); // int32
        byte[] bytes = new byte[4];
        Codec.write(wish, 100_000, bytes, 0);
        assertThat(bytes).containsExactly(0x00, 0x01, 0x86, 0xA0);
        assertThat(Codec.read(wish, bytes, 0)).isEqualTo(100_000);
    }

    @Test
    void aMissingValueIsNotANumber() {
        for (Register one : new Register[] {pcs.get(701, "W"), bms.get(802, "SoC"), pcs.get(704, "WSet"), bms.get(802, "Evt1")}) {
            byte[] bytes = new byte[one.size() * 2];
            Codec.write(one, Codec.missing(one), bytes, 0);
            assertThat(Codec.read(one, bytes, 0)).as(one.type()).isNaN();
        }
    }

    @Test
    void aTooBigNumberStaysAtTheEndOfTheScaleAndNeverTurnsNegative() {
        assertThat(Codec.fit(pcs.get(701, "W"), 40_000)).isEqualTo(32_767);
        assertThat(Codec.fit(pcs.get(701, "W"), -40_000)).isEqualTo(-32_767);
        assertThat(Codec.fit(bms.get(802, "SoC"), 70_000)).isEqualTo(65_534);
        assertThat(Codec.fit(bms.get(802, "SoC"), -3)).isZero();
    }
}
