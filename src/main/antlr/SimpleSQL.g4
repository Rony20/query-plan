grammar SimpleSQL;

@header {
package com.queryPlan;
}

// Parser Rules
sqlStatement
    : selectStatement EOF
    ;

selectStatement
    : SELECT selectList FROM tableSource whereClause?
    ;

selectList
    : STAR
    | columnName (COMMA columnName)*
    ;

whereClause
    : WHERE condition
    ;

condition
    : predicate (andOr predicate)*
    ;

andOr
    : AND
    | OR
    ;

predicate
    : columnName comparisonOperator value
    | columnName comparisonOperator columnName
    | columnName IN LPAREN selectStatement RPAREN
    | columnName NOT IN LPAREN selectStatement RPAREN
    ;

comparisonOperator
    : EQ
    | NEQ
    | LT
    | GT
    | LTE
    | GTE
    ;

tableSource
    : tableName
    | LPAREN selectStatement RPAREN (AS? IDENTIFIER)?
    ;

tableName
    : IDENTIFIER
    ;

columnName
    : IDENTIFIER
    ;

value
    : NUMBER
    | STRING
    | NULL
    | LPAREN selectStatement RPAREN
    ;

// Lexer Rules
SELECT      : S E L E C T ;
FROM        : F R O M ;
WHERE       : W H E R E ;
AND         : A N D ;
OR          : O R ;
IN          : I N ;
NOT         : N O T ;
AS          : A S ;
NULL        : N U L L ;

STAR        : '*' ;
COMMA       : ',' ;
LPAREN      : '(' ;
RPAREN      : ')' ;
EQ          : '=' ;
NEQ         : '!=' | '<>' ;
LT          : '<' ;
GT          : '>' ;
LTE         : '<=' ;
GTE         : '>=' ;

IDENTIFIER  : [a-zA-Z_][a-zA-Z_0-9]* ;
NUMBER      : [0-9]+ ('.' [0-9]+)? ;
STRING      : '\'' (~['\r\n] | '\'\'')* '\'' ;

WS          : [ \t\r\n]+ -> skip ;

// Case-insensitive keywords
fragment A : [aA] ;
fragment B : [bB] ;
fragment C : [cC] ;
fragment D : [dD] ;
fragment E : [eE] ;
fragment F : [fF] ;
fragment G : [gG] ;
fragment H : [hH] ;
fragment I : [iI] ;
fragment J : [jJ] ;
fragment K : [kK] ;
fragment L : [lL] ;
fragment M : [mM] ;
fragment N : [nN] ;
fragment O : [oO] ;
fragment P : [pP] ;
fragment Q : [qQ] ;
fragment R : [rR] ;
fragment S : [sS] ;
fragment T : [tT] ;
fragment U : [uU] ;
fragment V : [vV] ;
fragment W : [wW] ;
fragment X : [xX] ;
fragment Y : [yY] ;
fragment Z : [zZ] ;