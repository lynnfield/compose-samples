package com.example.jetnews.flow.interests

import com.example.jetnews.data.RepositoryCall
import com.example.jetnews.data.await
import com.example.jetnews.data.interests.InterestsRepository
import com.genovich.components.Action
import com.genovich.components.OneOf
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope

/**
 * Everything the Interests screen lists.
 */
data class Interests(
    val topics: Map<String, List<String>>,
    val people: List<String>,
    val publications: List<String>
)

/**
 * Loads topics, people and publications from [repository] in parallel. The first error (in list
 * order) wins and cancels the loads that are still running.
 *
 * A leaf: three repository calls at once is plumbing over a platform object, not a flow.
 */
class LoadInterests(
    val repository: InterestsRepository
) : Action<Unit, OneOf<Interests, Throwable>>() {

    override suspend fun invoke(input: Unit): OneOf<Interests, Throwable> = coroutineScope {
        val loadTopics: RepositoryCall<Map<String, List<String>>> = repository::getTopics
        val loadPeople: RepositoryCall<List<String>> = repository::getPeople
        val loadPublications: RepositoryCall<List<String>> = repository::getPublications
        val topicsAsync = async { loadTopics.await() }
        val peopleAsync = async { loadPeople.await() }
        val publicationsAsync = async { loadPublications.await() }
        val topics = when (val result = topicsAsync.await()) {
            is OneOf.First -> result.first
            is OneOf.Second -> {
                coroutineContext.cancelChildren()
                return@coroutineScope result
            }
        }
        val people = when (val result = peopleAsync.await()) {
            is OneOf.First -> result.first
            is OneOf.Second -> {
                coroutineContext.cancelChildren()
                return@coroutineScope result
            }
        }
        val publications = when (val result = publicationsAsync.await()) {
            is OneOf.First -> result.first
            is OneOf.Second -> return@coroutineScope result
        }
        OneOf.First(Interests(topics, people, publications))
    }
}
