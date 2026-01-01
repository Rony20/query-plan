package com.queryPlan.parser;

import com.queryPlan.model.NormalizationResult;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.ParseTree;

public class QueryNormalizer {

    public static NormalizationResult normalize(String sql) {
        QueryNormalizer normalizer = new QueryNormalizer();
        return normalizer.normalizeQuery(sql);
    }

    private NormalizationResult normalizeQuery(String sql) {
        try {
            // Lexer and Parser setup
            CharStream input = CharStreams.fromString(sql);
            com.queryPlan.SimpleSQLLexer lexer = new com.queryPlan.SimpleSQLLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            com.queryPlan.SimpleSQLParser parser = new com.queryPlan.SimpleSQLParser(tokens);

            // Remove default error listeners to avoid console noise
            parser.removeErrorListeners();
            lexer.removeErrorListeners();

            // Add custom error listener
            parser.addErrorListener(new BaseErrorListener() {
                @Override
                public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                        int line, int charPositionInLine, String msg,
                                        RecognitionException e) {
                    throw new RuntimeException("Syntax error at line " + line + ":" +
                            charPositionInLine + " - " + msg);
                }
            });

            // Parse the SQL
            ParseTree tree = parser.sqlStatement();

            // Visit the tree to normalize
            NormalizingVisitor visitor = new NormalizingVisitor();
            String normalized = visitor.visit(tree);

            return new NormalizationResult(normalized, visitor.getExtractedParameters());

        } catch (Exception e) {
            throw new RuntimeException("Failed to normalize query: " + e.getMessage(), e);
        }
    }

}