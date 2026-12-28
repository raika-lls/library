# R8 удаляет неиспользуемый код и сокращает имена (лекция 15).
# Gson находит поля по именам, поэтому у классов, которые он читает, имена менять нельзя.
-keepattributes Signature, *Annotation*
-keep class kz.team.bookdiary.model.** { *; }
-keep class kz.team.bookdiary.data.SearchResponse { *; }
-keep class kz.team.bookdiary.data.BookDto { *; }
-keep class kz.team.bookdiary.data.WorkDto { *; }
-keep class kz.team.bookdiary.data.ProfileDto { *; }
-keep class kz.team.bookdiary.data.PersonDto { *; }
-keep class kz.team.bookdiary.data.PeopleResponse { *; }
-keep class kz.team.bookdiary.data.FriendsResponse { *; }
