import org.hcl.Calc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class CalcTest {
    @Test
    public void sumTest() {
        Calc obj = new Calc();
        int result = obj.sum(2, 3);
        assertEquals(5, result);
    }

    @Test
    public void subtractTest() {
        Calc obj = new Calc();
        int result = obj.subtract(5, 3);
        assertEquals(2, result);
    }


}
