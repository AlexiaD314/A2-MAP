package interpreter.model.stmt;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.Optional;
import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.IExp;
import interpreter.model.type.StringType;
import interpreter.model.value.StringValue;
import interpreter.model.value.IValue;

public record CloseRFileStmt(IExp exp) implements IStmt {
    @Override
    public Optional<PrgState> execute(PrgState state) throws MyException {
        IValue val = exp.eval(state.getSymTable(), state.getHeap());
        if (!val.getType().equals(new StringType())) {
            throw new StatementException("closeRFile: expression " + exp + " is not a string.");
        }

        StringValue strVal = (StringValue) val;
        var fileTable = state.getFileTable();
        if (!fileTable.isDefined(strVal)) {
            throw new StatementException("closeRFile: file " + strVal + " is not opened.");
        }

        BufferedReader br = (BufferedReader) fileTable.lookup(strVal);
        try {
            br.close();
        } catch (IOException e) {
            throw new StatementException("closeRFile error: " + e.getMessage());
        }
        fileTable.remove(strVal);
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "closeRFile(" + exp + ")";
    }
}