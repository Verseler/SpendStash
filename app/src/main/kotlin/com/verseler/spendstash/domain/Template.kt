package com.verseler.spendstash.domain

data class LineTemplate(
  val name: String,
  val expected: Long,
  val direction: Direction,
  val fundedBy: FundedBy,
  val placeId: String,
)

data class GroupTemplate(
  val name: String,
  val newLineIsSetAside: Boolean,
  val lines: List<LineTemplate>,
)

fun Budget.toTemplate(): List<GroupTemplate> = groups.map { group ->
  GroupTemplate(
    name = group.name,
    newLineIsSetAside = group.newLineIsSetAside,
    lines = group.lines.map { line ->
      LineTemplate(
        name = line.name,
        expected = line.expected,
        direction = line.direction,
        fundedBy = normalizedFund(line.direction, line.fundedBy),
        placeId = line.placeId,
      )
    },
  )
}
