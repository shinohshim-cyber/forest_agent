from datetime import datetime, timedelta, timezone
from decimal import Decimal
from typing import Annotated

from pydantic import AfterValidator, BaseModel, ConfigDict, Field, PlainSerializer
from pydantic.alias_generators import to_camel

KST = timezone(timedelta(hours=9))
def bigint(value: str) -> str:
    if int(value) > 9223372036854775807:
        raise ValueError("ID exceeds signed bigint")
    return value


Id = Annotated[str, Field(pattern=r"^[1-9][0-9]{0,18}$", max_length=19), AfterValidator(bigint)]
Number = Annotated[Decimal, Field(allow_inf_nan=False, max_digits=36, decimal_places=24), PlainSerializer(float, when_used="json")]


class ApiModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, extra="forbid",
                              hide_input_in_errors=True, allow_inf_nan=False)


def timestamp(value: datetime) -> datetime:
    if value.tzinfo is None or value.utcoffset() is None:
        raise ValueError("Offset required")
    return value
