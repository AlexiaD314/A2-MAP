package interpreter.model.stmt;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import interpreter.controller.Controller;
import interpreter.controller.GarbageCollector;
import interpreter.exceptions.MyException;
import interpreter.model.PrgState;
import interpreter.model.exp.ValueExp;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.IValue;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import interpreter.repository.Repository;
import interpreter.view.Examples;

class ForkStmtTest {
    @TempDir
    Path tempDir;

    @Test
    void distinctIdsIsNotCompletedAndEmptyStackThrows() throws MyException {
        PrgState p1 = PrgState.of(new NopStmt());
        PrgState p2 = PrgState.of(new NopStmt());
        assertNotEquals(p1.getId(), p2.getId());
        assertTrue(p1.isNotCompleted());

        p1.oneStep();
        assertFalse(p1.isNotCompleted());
        assertThrows(MyException.class, p1::oneStep);
    }

    @Test
    void nonForkStatementsReturnEmptyOptional() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        Optional<PrgState> res = new VarDeclStmt("x", new IntType()).execute(state);
        assertTrue(res.isEmpty());
    }

    @Test
    void forkCreatesAChildWithACopyOfTheSymTableAndTheSharedStructures() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("v", new IntType()).execute(parent);
        var body = new AssignStmt("v", new ValueExp(new IntValue(32)));

        PrgState child = new ForkStmt(body).execute(parent).orElseThrow();

        assertNotEquals(parent.getId(), child.getId());
        assertSame(parent.getHeap(), child.getHeap());
        assertSame(parent.getOut(), child.getOut());
        assertSame(parent.getFileTable(), child.getFileTable());
        assertNotSame(parent.getSymTable(), child.getSymTable());

        child.oneStep();
        assertEquals(new IntValue(32), child.getSymTable().lookup("v"));
        assertEquals(new IntValue(0), parent.getSymTable().lookup("v"));
    }

    @Test
    void garbageCollectorKeepsAddressReferencedOnlyByChildSymTable() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        new VarDeclStmt("a", new RefType(new IntType())).execute(parent);
        new NewStmt("a", new ValueExp(new IntValue(77))).execute(parent);
        RefValue childOnlyRef = (RefValue) parent.getSymTable().lookup("a");

        new ForkStmt(new NopStmt()).execute(parent).orElseThrow();
        parent.getSymTable().put("a", new RefValue(0, new IntType()));

        Map<Integer, IValue> collected = GarbageCollector.safeGarbageCollector(
                List.of(
                        parent.getSymTable().toMap().values().iterator().next(),
                        childOnlyRef
                ),
                parent.getHeap().getContent()
        );
        assertTrue(collected.containsKey(childOnlyRef.address()));
        assertEquals(new IntValue(77), collected.get(childOnlyRef.address()));
    }

    @Test
    void ex11ProducesExpectedHeapOutAndSymTables() throws Exception {
        Path logPath = tempDir.resolve("ex11.log");
        PrgState initial = PrgState.of(Examples.EX11);
        Repository repo = new Repository(initial, logPath.toString());
        Controller ctrl = new Controller(repo, false);
        ctrl.allStep();

        assertEquals(new IntValue(10), initial.getSymTable().lookup("v"));

        RefValue mainRef = (RefValue) initial.getSymTable().lookup("a");
        assertEquals(1, mainRef.address());
        assertEquals(new IntValue(30), initial.getHeap().get(1));

        String outText = initial.getOut().toString();
        assertTrue(outText.contains("10"));
        assertTrue(outText.contains("30"));
        assertTrue(outText.contains("32"));
    }

    @Test
    void removeCompletedPrgKeepsOnlyRunningStates() throws MyException {
        PrgState running = PrgState.of(new NopStmt());
        PrgState completed = PrgState.of(new NopStmt());
        completed.oneStep();

        Repository repo = new Repository(
                running,
                tempDir.resolve("remove-completed.log").toString()
        );
        repo.setPrgList(List.of(running, completed));
        Controller ctrl = new Controller(repo, false);

        List<PrgState> remaining = ctrl.removeCompletedPrg(repo.getPrgList());
        assertEquals(1, remaining.size());
        assertEquals(running.getId(), remaining.getFirst().getId());
    }
}