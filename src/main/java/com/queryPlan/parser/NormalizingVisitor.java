package com.queryPlan.parser;

import com.queryPlan.model.ParameterBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class NormalizingVisitor extends com.queryPlan.SimpleSQLBaseVisitor<String> {
    private List<ParameterBinding> extractedParameters = new ArrayList<>();
    private int parameterPosition = 0;

    public List<ParameterBinding> getExtractedParameters() {
        return extractedParameters;
    }

    @Override
    public String visitSqlStatement(com.queryPlan.SimpleSQLParser.SqlStatementContext ctx) {
        return visit(ctx.selectStatement());
    }

    @Override
    public String visitSelectStatement(com.queryPlan.SimpleSQLParser.SelectStatementContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("SELECT ");
        sb.append(visit(ctx.selectList()));
        sb.append(" FROM ");
        sb.append(visit(ctx.tableSource()));

        if (ctx.whereClause() != null) {
            sb.append(" ");
            sb.append(visit(ctx.whereClause()));
        }

        return sb.toString();
    }

    @Override
    public String visitSelectList(com.queryPlan.SimpleSQLParser.SelectListContext ctx) {
        if (ctx.STAR() != null) {
            return "*";
        }

        List<String> columns = new ArrayList<>();
        for (com.queryPlan.SimpleSQLParser.ColumnNameContext col : ctx.columnName()) {
            columns.add(visit(col));
        }
        Collections.sort(columns);
        return String.join(", ", columns);
    }

    @Override
    public String visitWhereClause(com.queryPlan.SimpleSQLParser.WhereClauseContext ctx) {
        return "WHERE " + visit(ctx.condition());
    }

    @Override
    public String visitCondition(com.queryPlan.SimpleSQLParser.ConditionContext ctx) {
        List<String> predicates = new ArrayList<>();
        List<String> operators = new ArrayList<>();

        // Collect all predicates and operators
        for (int i = 0; i < ctx.predicate().size(); i++) {
            predicates.add(visit(ctx.predicate(i)));
            if (i < ctx.andOr().size()) {
                operators.add(visit(ctx.andOr(i)));
            }
        }

        // For semantic equivalence: sort predicates connected by AND
        // (Only if all operators are AND)
        boolean allAnd = operators.stream().allMatch(op -> op.equals("AND"));
        if (allAnd && predicates.size() > 1) {
            Collections.sort(predicates);
        }

        // Reconstruct condition
        StringBuilder sb = new StringBuilder();
        sb.append(predicates.get(0));
        for (int i = 0; i < operators.size(); i++) {
            sb.append(" ").append(operators.get(i)).append(" ");
            sb.append(predicates.get(i + 1));
        }

        return sb.toString();
    }

    @Override
    public String visitAndOr(com.queryPlan.SimpleSQLParser.AndOrContext ctx) {
        return ctx.AND() != null ? "AND" : "OR";
    }

    @Override
    public String visitPredicate(com.queryPlan.SimpleSQLParser.PredicateContext ctx) {
        if (ctx.IN() != null) {
            String left = visit(ctx.columnName(0));
            String subquery = visit(ctx.selectStatement());
            if (ctx.NOT() != null) {
                return left + " NOT IN (" + subquery + ")";
            } else {
                return left + " IN (" + subquery + ")";
            }
        }

        String left = visit(ctx.columnName(0));
        String operator = visit(ctx.comparisonOperator());
        String right;

        if (ctx.columnName().size() > 1) {
            right = visit(ctx.columnName(1));
        } else {
            right = visit(ctx.value());
        }

        return left + " " + operator + " " + right;
    }

    @Override
    public String visitComparisonOperator(com.queryPlan.SimpleSQLParser.ComparisonOperatorContext ctx) {
        if (ctx.EQ() != null) return "=";
        if (ctx.NEQ() != null) return "!=";
        if (ctx.LT() != null) return "<";
        if (ctx.GT() != null) return ">";
        if (ctx.LTE() != null) return "<=";
        if (ctx.GTE() != null) return ">=";
        return ctx.getText();
    }

    @Override
    public String visitTableSource(com.queryPlan.SimpleSQLParser.TableSourceContext ctx) {
        if (ctx.tableName() != null) {
            return visit(ctx.tableName());
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append("(");
            sb.append(visit(ctx.selectStatement()));
            sb.append(")");

            if (ctx.IDENTIFIER() != null) {
                sb.append(" ").append(ctx.IDENTIFIER().getText().toLowerCase());
            }

            return sb.toString();
        }
    }

    @Override
    public String visitTableName(com.queryPlan.SimpleSQLParser.TableNameContext ctx) {
        return ctx.IDENTIFIER().getText().toLowerCase();
    }

    @Override
    public String visitColumnName(com.queryPlan.SimpleSQLParser.ColumnNameContext ctx) {
        return ctx.IDENTIFIER().getText().toLowerCase();
    }

    @Override
    public String visitValue(com.queryPlan.SimpleSQLParser.ValueContext ctx) {
        if (ctx.NULL() != null) {
            extractedParameters.add(new ParameterBinding(parameterPosition++, "NULL", ParameterBinding.ParameterType.NULL));
            return "NULL";
        }

        if (ctx.selectStatement() != null) {
            return "(" + visit(ctx.selectStatement()) + ")";
        }

        // Extract parameter and replace with placeholder
        if (ctx.NUMBER() != null) {
            String numberText = ctx.NUMBER().getText();
            try {
                if (numberText.contains(".")) {
                    extractedParameters.add(new ParameterBinding(parameterPosition++, Double.parseDouble(numberText), ParameterBinding.ParameterType.NUMBER));
                } else {
                    extractedParameters.add(new ParameterBinding(parameterPosition++, Long.parseLong(numberText), ParameterBinding.ParameterType.NUMBER));
                }
            } catch (NumberFormatException e) {
                extractedParameters.add(new ParameterBinding(parameterPosition++, numberText, ParameterBinding.ParameterType.STRING));
            }
        } else if (ctx.STRING() != null) {
            String stringValue = ctx.STRING().getText();
            // Remove surrounding quotes
            stringValue = stringValue.substring(1, stringValue.length() - 1);
            // Handle escaped quotes
            stringValue = stringValue.replace("''", "'");
            extractedParameters.add(new ParameterBinding(parameterPosition++, stringValue, ParameterBinding.ParameterType.STRING));
        }

        return "?";
    }
}