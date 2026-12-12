One-Pass SIC/XE Assembler

A Java-based implementation of a modified SIC/XE One-Pass Assembler. The project processes assembly language source code, rearranges statements to reduce forward references, maintains symbol and literal tables, and prepares the information required for object code generation.

Project Overview

The assembler follows a modified one-pass assembly approach:

1. Reads the assembly source file.
2. Rearranges source statements to minimize forward references.
3. Processes the rearranged source using a single pass.
4. Maintains the Symbol Table (SYMTAB) and Literal Table.
5. Handles forward references and literal pools.
6. Prepares intermediate information for object code generation.

The project is implemented in Java.

Supported Features

Instruction Formats

The assembler is designed to support six instruction formats:

Format	Size	Description
Format 1	1 byte	Opcode
Format 2	2 bytes	Opcode and registers
Format 3	3 bytes	PC-relative addressing
Format 4	4 bytes	Extended addressing
Format 5	3 bytes	Register and constant instructions (ADDK, SUBK)
Format 6	3 bytes	Direct addressing using the & prefix

Directives

The supported assembler directives are:

* START
* END
* LTORG
* RESW
* RESB
* WORD
* BYTE

Symbol Table

The Symbol Table stores:

* Symbol name
* Address
* Definition status
* Forward reference list

Literal Table

The Literal Table handles:

* Character literals: =C'...'
* Hexadecimal literals: =X'...'
* Literal length and address
* Literal pool placement
* Forward references to literals

Source Rearrangement

Before Pass One, the source code is rearranged to move eligible variable definitions closer to the beginning of the program.

The rearrangement process preserves the original order of executable instructions and avoids moves that would make previously valid Format 3 PC-relative references out of range.

Project Structure

The project is organized into separate Java classes:

Class	Responsibility
AssemblyReader	Reads and parses the assembly source file.
SourceLine	Represents an individual source statement.
Rearrangement	Rearranges source statements according to the project rules.
ForwardReference	Stores information about a forward reference.
SymbolEntry	Represents an individual symbol.
SymbolTable	Manages symbols and their forward references.
LiteralReference	Stores references to literals.
LiteralEntry	Represents an individual literal.
LiteralTable	Manages literals and literal pools.
IntermediateLine	Stores intermediate information for each source statement.
PassOne	Performs the one-pass processing and updates the tables.
PassOneResult	Stores the results produced by Pass One.

Object Code Generation: A separate component is intended to use the results of Pass One to generate the final object program.

Technologies Used

* Java
* IntelliJ IDEA
* Git & GitHub

How to Run

1. Clone the repository:

git clone <repository-url>

2. Open the project in IntelliJ IDEA.
3. Make sure the Java SDK is configured.
4. Add your assembly source file to the project or provide its file path.
5. Run the project’s main class.

Input and Output

Input: An assembly language source file containing SIC/XE instructions and supported directives.

Expected outputs:

* Rearranged source file.
* Intermediate results from Pass One.
* Symbol Table and Literal Table information.
* Object program and trace file after the corresponding components are completed.

Project Status

The project is being developed incrementally. Source reading, rearrangement, symbol management, literal management, and Pass One are being implemented as separate components.

Authors

Developed as a Computer Engineering academic project.
