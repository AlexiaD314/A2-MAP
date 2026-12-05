package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.adt.IDictionary;
import interpreter.model.exp.IExp;
import interpreter.model.type.BoolType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IValue;
import java.util.Optional;

public record IfStmt(IExp cond, IStmt thenS, IStmt elseS) implements IStmt {

    @Override
    public Optional<PrgState> execute(PrgState state) throws MyException {
        IDictionary<String, IValue> symTable = state.getSymTable();
        IValue val = cond.eval(state.getSymTable(), state.getHeap());
        if (!val.getType().equals(new BoolType())) {
            throw new MyException("Conditional expression is not a boolean.");
        }
        BoolValue boolVal = (BoolValue) val;
        if (boolVal.val()) {
            state.getExeStack().push(thenS);
        } else {
            state.getExeStack().push(elseS);
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "(if " + cond.toString() + " then " + thenS.toString() + " else " + elseS.toString() + ")";
    }
}